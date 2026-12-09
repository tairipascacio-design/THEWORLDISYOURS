import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { StatusBar } from 'expo-status-bar';
import * as Linking from 'expo-linking';
import { Ionicons } from '@expo/vector-icons';
import { LinearGradient } from 'expo-linear-gradient';
import {
  BuildRecord,
  LogEntry,
  ProjectRecord,
  SanitizedEnvStatus,
  TopologyStatus,
} from './types/tug777';
import { GoldParticlesCanvas } from './components/GoldParticlesCanvas';
import { TugBanner, TugGlobalWatermarks } from './components/TugBrandMarks';
import { SplashScreen } from './components/SplashScreen';
import { InfraTopologyStrip } from './components/InfraTopologyStrip';
import { ProjectStudio } from './components/ProjectStudio';
import { BuildAndSignConsole } from './components/BuildAndSignConsole';
import { DistributionView } from './components/DistributionView';
import { InfraConfigPanel } from './components/InfraConfigPanel';
import { PublicSharePage } from './components/PublicSharePage';
import { LoginScreen } from './components/LoginScreen';
import {
  getApiBaseUrl,
  loadPersistedSession,
  setMemorySessionToken,
  subscribeLogsStream,
  tugFetch,
} from './utils/api';

type ActiveTab = 'projects' | 'build' | 'distribution' | 'infra';

export default function App() {
  const [publicBuildId, setPublicBuildId] = useState<string | null>(null);
  const [authChecked, setAuthChecked] = useState(false);
  const [authenticated, setAuthenticated] = useState(false);
  const [authUser, setAuthUser] = useState<string | null>(null);
  const [needsSetup, setNeedsSetup] = useState(false);
  const [showSplash, setShowSplash] = useState(true);

  const [activeTab, setActiveTab] = useState<ActiveTab>('projects');
  const [topology, setTopology] = useState<TopologyStatus | null>(null);
  const [topoLoading, setTopoLoading] = useState(false);
  const [envStatus, setEnvStatus] = useState<SanitizedEnvStatus | null>(null);
  const [projects, setProjects] = useState<ProjectRecord[]>([]);
  const [selectedProjectId, setSelectedProjectId] = useState<string | null>(
    null,
  );
  const [builds, setBuilds] = useState<BuildRecord[]>([]);
  const [selectedBuildId, setSelectedBuildId] = useState<string | null>(null);
  const [logs, setLogs] = useState<LogEntry[]>([]);

  useEffect(() => {
    Linking.getInitialURL()
      .then((url) => {
        if (!url) return;
        const parsed = Linking.parse(url);
        const path = parsed.path || '';
        if (path.startsWith('descarga/')) {
          setPublicBuildId(path.replace('descarga/', '').split('/')[0] || null);
        } else if (path.startsWith('share/')) {
          setPublicBuildId(path.replace('share/', '').split('/')[0] || null);
        }
      })
      .catch(() => {});
  }, []);

  const checkAuth = useCallback(async () => {
    if (publicBuildId) return;
    try {
      await loadPersistedSession();
      if (!getApiBaseUrl()) {
        setAuthenticated(false);
        return;
      }
      const resp = await tugFetch('/api/auth/status');
      const data = (await resp.json()) as {
        ok?: boolean;
        authenticated?: boolean;
        user?: string | null;
        needsSetup?: boolean;
      };
      if (data.ok) {
        setAuthenticated(Boolean(data.authenticated));
        setAuthUser(data.user || null);
        setNeedsSetup(Boolean(data.needsSetup));
      }
    } catch {
      // Keep current state
    } finally {
      setAuthChecked(true);
    }
  }, [publicBuildId]);

  useEffect(() => {
    void checkAuth();
  }, [checkAuth]);

  const loadTopology = useCallback(async () => {
    setTopoLoading(true);
    try {
      const resp = await tugFetch('/api/infra/topology');
      if (resp.status === 401) {
        setAuthenticated(false);
        return;
      }
      const data = (await resp.json()) as {
        ok?: boolean;
        topology?: TopologyStatus;
        env?: SanitizedEnvStatus;
      };
      if (data.ok) {
        if (data.topology) setTopology(data.topology);
        if (data.env) setEnvStatus(data.env);
      }
    } catch {
      // Keep previous topology
    } finally {
      setTopoLoading(false);
    }
  }, []);

  const loadWorkspaceData = useCallback(async () => {
    try {
      const [projResp, bldResp] = await Promise.all([
        tugFetch('/api/projects'),
        tugFetch('/api/builds'),
      ]);
      if (projResp.status === 401 || bldResp.status === 401) {
        setAuthenticated(false);
        return;
      }
      const projData = (await projResp.json()) as {
        ok?: boolean;
        projects?: ProjectRecord[];
      };
      const bldData = (await bldResp.json()) as {
        ok?: boolean;
        builds?: BuildRecord[];
      };
      if (projData.ok) {
        const list = projData.projects || [];
        setProjects(list);
        setSelectedProjectId((prev) => prev || list[0]?.id || null);
      }
      if (bldData.ok) {
        const list = bldData.builds || [];
        setBuilds(list);
        setSelectedBuildId((prev) => prev || list[0]?.id || null);
      }
    } catch {
      // Ignore transient load error
    }
  }, []);

  useEffect(() => {
    if (publicBuildId || !authenticated) return;
    void loadTopology();
    void loadWorkspaceData();

    const unsubscribe = subscribeLogsStream({
      onHistory: (entries) => {
        setLogs(entries as LogEntry[]);
      },
      onLog: (entry) => {
        setLogs((prev) => [...prev.slice(-249), entry as LogEntry]);
      },
    });

    return () => {
      unsubscribe();
    };
  }, [publicBuildId, authenticated, loadTopology, loadWorkspaceData]);

  const hasPendingBuilds = useMemo(
    () => builds.some((b) => b.status === 'queued' || b.status === 'running'),
    [builds],
  );

  useEffect(() => {
    if (publicBuildId || !authenticated || !hasPendingBuilds) return;
    const timer = setInterval(() => {
      void loadWorkspaceData();
    }, 1800);
    return () => clearInterval(timer);
  }, [publicBuildId, authenticated, hasPendingBuilds, loadWorkspaceData]);

  const handleProjectCreated = (project: ProjectRecord) => {
    setProjects((prev) => {
      const filtered = prev.filter((p) => p.id !== project.id);
      return [project, ...filtered];
    });
    setSelectedProjectId(project.id);
  };

  const handleTriggerBuild = async (
    projectId: string,
    target: 'web' | 'apk' | 'aab',
    version = '1.0.0',
  ) => {
    setActiveTab('build');
    try {
      const resp = await tugFetch('/api/builds', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ projectId, target, version }),
      });
      if (resp.status === 401) {
        setAuthenticated(false);
        return;
      }
      const data = (await resp.json()) as {
        ok?: boolean;
        build?: BuildRecord;
      };
      if (data.ok && data.build) {
        const created = data.build;
        setBuilds((prev) => [
          created,
          ...prev.filter((b) => b.id !== created.id),
        ]);
        setSelectedBuildId(created.id);
        await loadWorkspaceData();
      }
    } catch {
      // Ignore transient network failure
    }
  };

  const handleLogout = async () => {
    await tugFetch('/api/auth/logout', { method: 'POST' }).catch(() => {});
    await setMemorySessionToken(null);
    setAuthenticated(false);
    setAuthUser(null);
    setLogs([]);
    await checkAuth();
  };

  return (
    <SafeAreaProvider>
      <SafeAreaView style={styles.safeArea} edges={['top', 'bottom']}>
        <StatusBar style="light" backgroundColor="#000000" />

        {publicBuildId ? (
          <PublicSharePage
            buildId={publicBuildId}
            onBackToPanel={() => setPublicBuildId(null)}
          />
        ) : !authChecked ? (
          <View style={styles.loadingScreen}>
            <ActivityIndicator size="small" color="#d4af37" />
            <Text style={styles.loadingText}>Verificando sesión TUG777...</Text>
          </View>
        ) : !authenticated ? (
          <>
            <LoginScreen
              needsSetup={needsSetup}
              onAuthenticated={(user) => {
                setAuthUser(user);
                setNeedsSetup(false);
                setAuthenticated(true);
              }}
            />
            <TugGlobalWatermarks />
          </>
        ) : (
          <View style={styles.root}>
            <GoldParticlesCanvas density={26} />

            {/* Sticky Header */}
            <View style={styles.header}>
              <View style={styles.headerTopRow}>
                <View>
                  <Text style={styles.brandTitle}>TUG777</Text>
                  <Text style={styles.brandSubtitle}>
                    PLATFORM APPS • ACTIVA
                  </Text>
                </View>

                <View style={styles.headerActions}>
                  <TouchableOpacity
                    activeOpacity={0.85}
                    onPress={() => {
                      if (selectedProjectId) {
                        void handleTriggerBuild(selectedProjectId, 'web');
                      } else {
                        setActiveTab('build');
                      }
                    }}
                    style={styles.ctaWrap}
                  >
                    <LinearGradient
                      colors={['#f3d97d', '#d4af37', '#9d741c']}
                      style={styles.ctaBtn}
                    >
                      <Ionicons name="hammer" size={14} color="#050505" />
                      <Text style={styles.ctaText}>
                        {hasPendingBuilds ? 'Encolar App' : 'Compilar App'}
                      </Text>
                    </LinearGradient>
                  </TouchableOpacity>

                  <TouchableOpacity
                    onPress={() => void handleLogout()}
                    accessibilityLabel={`Cerrar sesión (${authUser || 'admin'})`}
                    style={styles.logoutBtn}
                  >
                    <Ionicons
                      name="log-out-outline"
                      size={16}
                      color="#a3a3a3"
                    />
                  </TouchableOpacity>
                </View>
              </View>

              {/* Mobile Tab Bar */}
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={styles.tabBar}
              >
                {(
                  [
                    { id: 'projects', label: 'Proyectos' },
                    { id: 'build', label: 'Compilación' },
                    { id: 'distribution', label: 'Distribución' },
                    { id: 'infra', label: 'Infra y .env' },
                  ] as const
                ).map((item) => {
                  const active = activeTab === item.id;
                  return (
                    <TouchableOpacity
                      key={item.id}
                      onPress={() => setActiveTab(item.id)}
                      style={[styles.tabPill, active && styles.tabPillActive]}
                    >
                      <Text
                        style={[
                          styles.tabText,
                          active && styles.tabTextActive,
                        ]}
                      >
                        {item.label}
                      </Text>
                    </TouchableOpacity>
                  );
                })}
              </ScrollView>
            </View>

            {/* Live Infrastructure Topology Strip */}
            <InfraTopologyStrip
              topology={topology}
              loading={topoLoading}
              onRefresh={() => void loadTopology()}
            />

            {/* Main Scrollable Content */}
            <ScrollView contentContainerStyle={styles.mainContent}>
              {/* Hero Banner */}
              <View style={styles.heroCard}>
                <TugBanner height={170} style={styles.heroBanner} />
                <View style={styles.heroBody}>
                  <Text style={styles.heroMeta}>
                    TUG777 · WEB + ANDROID (.APK / .AAB)
                  </Text>
                  <Text style={styles.heroTitle}>
                    Creación, Compilación Firmada y Distribución Directa
                  </Text>
                  <Text style={styles.heroDesc}>
                    Importa repositorios desde GitHub o inicia desde cero,
                    orquesta código vía /v1/ai, inyecta el sello TUG777 y publica
                    descargas con QR.
                  </Text>
                </View>
              </View>

              {activeTab === 'projects' && (
                <ProjectStudio
                  defaultGithubUser={
                    envStatus?.GITHUB_DEFAULT_USER || 'tairipascacio-design'
                  }
                  envStatus={envStatus}
                  projects={projects}
                  selectedProjectId={selectedProjectId}
                  onSelectProject={setSelectedProjectId}
                  onProjectCreated={handleProjectCreated}
                  onQuickBuild={(projId, target) =>
                    void handleTriggerBuild(projId, target)
                  }
                />
              )}

              {activeTab === 'build' && (
                <BuildAndSignConsole
                  projects={projects}
                  selectedProjectId={selectedProjectId}
                  builds={builds}
                  logs={logs}
                  onTriggerBuild={(projId, target, ver) =>
                    void handleTriggerBuild(projId, target, ver)
                  }
                  onProjectUpdated={handleProjectCreated}
                  onInspectDelivery={(buildId) => {
                    setSelectedBuildId(buildId);
                    setActiveTab('distribution');
                  }}
                />
              )}

              {activeTab === 'distribution' && (
                <DistributionView
                  builds={builds}
                  selectedBuildId={selectedBuildId}
                  onSelectBuild={setSelectedBuildId}
                />
              )}

              {activeTab === 'infra' && (
                <InfraConfigPanel
                  env={envStatus}
                  topology={topology}
                  onSaved={(newEnv, newTopo) => {
                    setEnvStatus(newEnv);
                    setTopology(newTopo);
                  }}
                />
              )}
            </ScrollView>

            {/* Fixed plain-text "tug777" watermark */}
            <TugGlobalWatermarks />

            {showSplash ? (
              <SplashScreen onComplete={() => setShowSplash(false)} />
            ) : null}
          </View>
        )}
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

const styles = StyleSheet.create({
  safeArea: {
    flex: 1,
    backgroundColor: '#000000',
  },
  root: {
    flex: 1,
    backgroundColor: '#000000',
  },
  loadingScreen: {
    flex: 1,
    backgroundColor: '#000000',
    justifyContent: 'center',
    alignItems: 'center',
    gap: 10,
  },
  loadingText: {
    fontSize: 12,
    color: '#d4af37',
  },
  header: {
    borderBottomWidth: 1,
    borderBottomColor: 'rgba(212,175,55,0.3)',
    backgroundColor: 'rgba(0,0,0,0.95)',
  },
  headerTopRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 16,
    paddingVertical: 12,
  },
  brandTitle: {
    fontSize: 20,
    fontWeight: '900',
    fontStyle: 'italic',
    letterSpacing: 2,
    color: '#d4af37',
  },
  brandSubtitle: {
    marginTop: 2,
    fontSize: 10,
    fontWeight: '600',
    letterSpacing: 1.8,
    color: 'rgba(212,175,55,0.85)',
  },
  headerActions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  ctaWrap: {
    borderRadius: 8,
    overflow: 'hidden',
  },
  ctaBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  ctaText: {
    fontSize: 12,
    fontWeight: '700',
    color: '#050505',
  },
  logoutBtn: {
    borderRadius: 8,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#000000',
    padding: 8,
  },
  tabBar: {
    borderTopWidth: 1,
    borderTopColor: '#171717',
    paddingHorizontal: 16,
    paddingVertical: 8,
    gap: 8,
  },
  tabPill: {
    borderRadius: 8,
    backgroundColor: '#0a0a0a',
    paddingHorizontal: 14,
    paddingVertical: 7,
  },
  tabPillActive: {
    backgroundColor: '#d4af37',
  },
  tabText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#a3a3a3',
  },
  tabTextActive: {
    color: '#000000',
    fontWeight: '700',
  },
  mainContent: {
    padding: 16,
    paddingBottom: 64,
    gap: 16,
  },
  heroCard: {
    borderRadius: 14,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.35)',
    backgroundColor: '#050505',
    overflow: 'hidden',
  },
  heroBanner: {
    borderRadius: 0,
    borderWidth: 0,
    borderBottomWidth: 1,
    borderBottomColor: 'rgba(212,175,55,0.25)',
  },
  heroBody: {
    padding: 16,
    gap: 8,
  },
  heroMeta: {
    fontSize: 11,
    fontWeight: '700',
    color: '#d4af37',
  },
  heroTitle: {
    fontSize: 20,
    fontWeight: '700',
    color: '#ffffff',
  },
  heroDesc: {
    fontSize: 13,
    lineHeight: 19,
    color: '#a3a3a3',
  },
});
