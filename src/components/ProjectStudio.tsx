import { useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { LinearGradient } from 'expo-linear-gradient';
import {
  filterGithubRepos,
  GithubRepoItem,
  ProjectRecord,
  SanitizedEnvStatus,
} from '../types/tug777';
import { tugFetch } from '../utils/api';
import { SelectField } from './SelectField';

interface ProjectStudioProps {
  defaultGithubUser: string;
  envStatus: SanitizedEnvStatus | null;
  projects: ProjectRecord[];
  selectedProjectId: string | null;
  onSelectProject: (id: string) => void;
  onProjectCreated: (project: ProjectRecord) => void;
  onQuickBuild: (projectId: string, target: 'web' | 'apk' | 'aab') => void;
}

export function ProjectStudio({
  defaultGithubUser,
  envStatus,
  projects,
  selectedProjectId,
  onSelectProject,
  onProjectCreated,
  onQuickBuild,
}: ProjectStudioProps) {
  const [mode, setMode] = useState<'scratch' | 'github'>('scratch');

  // Scratch creator state
  const [appName, setAppName] = useState('');
  const [appDesc, setAppDesc] = useState('');
  const [platform, setPlatform] = useState<'hybrid' | 'web' | 'android'>('hybrid');
  const [packageId, setPackageId] = useState('');
  const [creating, setCreating] = useState(false);
  const [createMsg, setCreateMsg] = useState<string | null>(null);

  // GitHub importer state
  const [ghUser, setGhUser] = useState(defaultGithubUser || 'tairipascacio-design');
  const [ghRepos, setGhRepos] = useState<GithubRepoItem[]>([]);
  const [ghQuery, setGhQuery] = useState('');
  const [ghLang, setGhLang] = useState('ALL');
  const [ghLoading, setGhLoading] = useState(false);
  const [ghError, setGhError] = useState<string | null>(null);
  const [cloningRepo, setCloningRepo] = useState<string | null>(null);

  // Workspace file explorer & /v1/ai orchestrator state
  const [files, setFiles] = useState<string[]>([]);
  const [activeFile, setActiveFile] = useState<string | null>(null);
  const [fileContent, setFileContent] = useState<string>('');
  const [aiPrompt, setAiPrompt] = useState('');
  const [aiProvider, setAiProvider] = useState<'gemini' | 'custom'>('gemini');
  const [aiRunning, setAiRunning] = useState(false);
  const [aiStatusMsg, setAiStatusMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const configuredGeminiModel = envStatus?.GEMINI_MODEL || 'gemini-2.5-flash';
  const configuredCustomModel = envStatus?.CUSTOM_AI_MODEL || 'warcore-local-v1';

  useEffect(() => {
    if (defaultGithubUser && !ghUser) {
      setGhUser(defaultGithubUser);
    }
  }, [defaultGithubUser, ghUser]);

  const selectedProject = useMemo(
    () => projects.find((p) => p.id === selectedProjectId) || projects[0] || null,
    [projects, selectedProjectId],
  );

  useEffect(() => {
    if (!selectedProject) {
      setFiles([]);
      setActiveFile(null);
      setFileContent('');
      return;
    }
    let cancelled = false;
    tugFetch(`/api/projects/${encodeURIComponent(selectedProject.id)}/files`)
      .then((r) => r.json())
      .then((data: { ok?: boolean; files?: string[] }) => {
        if (!cancelled && data.ok) {
          const list = data.files || [];
          setFiles(list);
          const defaultFile = list.includes('index.html')
            ? 'index.html'
            : list[0] || null;
          setActiveFile(defaultFile);
        }
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [selectedProject?.id, selectedProject?.updatedAt]);

  useEffect(() => {
    if (!selectedProject || !activeFile) {
      setFileContent('');
      return;
    }
    let cancelled = false;
    tugFetch(
      `/api/projects/${encodeURIComponent(selectedProject.id)}/file?path=${encodeURIComponent(activeFile)}`,
    )
      .then((r) => r.json())
      .then((data: { ok?: boolean; content?: string }) => {
        if (!cancelled && data.ok) {
          setFileContent(data.content || '');
        }
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [selectedProject?.id, activeFile, selectedProject?.updatedAt]);

  const handleCreateScratch = async () => {
    if (!appName.trim()) {
      setCreateMsg('Escribe un nombre para la aplicación.');
      return;
    }
    setCreating(true);
    setCreateMsg(null);
    try {
      const resp = await tugFetch('/api/projects', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name: appName.trim(),
          description: appDesc.trim(),
          platform,
          packageId: packageId.trim() || undefined,
        }),
      });
      const data = (await resp.json()) as {
        ok?: boolean;
        error?: string;
        project?: ProjectRecord;
      };
      if (!data.ok || !data.project) {
        setCreateMsg(data.error || 'Error creando proyecto.');
      } else {
        onProjectCreated(data.project);
        setAppName('');
        setAppDesc('');
        setPackageId('');
        setCreateMsg(
          `Proyecto "${data.project.name}" creado en ${data.project.workspacePath}`,
        );
      }
    } catch (err) {
      setCreateMsg((err as Error).message);
    } finally {
      setCreating(false);
    }
  };

  const fetchGithubRepos = async (userToFetch?: string) => {
    const targetUser = (userToFetch ?? ghUser).trim() || 'tairipascacio-design';
    setGhLoading(true);
    setGhError(null);
    try {
      const resp = await tugFetch(
        `/api/github/repos?user=${encodeURIComponent(targetUser)}`,
      );
      const data = (await resp.json()) as {
        ok?: boolean;
        error?: string;
        repos?: GithubRepoItem[];
      };
      if (!data.ok) {
        setGhError(data.error || 'Error consultando GitHub API.');
        setGhRepos([]);
      } else {
        setGhRepos(data.repos || []);
      }
    } catch (err) {
      setGhError((err as Error).message);
    } finally {
      setGhLoading(false);
    }
  };

  const handleCloneRepo = async (repo: GithubRepoItem) => {
    setCloningRepo(repo.fullName);
    setGhError(null);
    try {
      const [owner, name] = repo.fullName.split('/');
      const resp = await tugFetch('/api/github/clone', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          owner,
          repo: name,
          cloneUrl: repo.cloneUrl,
          language: repo.language,
          description: repo.description,
        }),
      });
      const data = (await resp.json()) as {
        ok?: boolean;
        error?: string;
        project?: ProjectRecord;
      };
      if (!data.ok || !data.project) {
        setGhError(data.error || 'Error clonando repositorio.');
      } else {
        onProjectCreated(data.project);
      }
    } catch (err) {
      setGhError((err as Error).message);
    } finally {
      setCloningRepo(null);
    }
  };

  const handleAiScaffold = async () => {
    if (!selectedProject || !aiPrompt.trim()) return;
    setAiRunning(true);
    setAiStatusMsg(null);
    try {
      const resp = await tugFetch('/v1/ai/scaffold', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          projectId: selectedProject.id,
          instruction: aiPrompt.trim(),
          provider: aiProvider,
          model:
            aiProvider === 'gemini'
              ? configuredGeminiModel
              : configuredCustomModel,
        }),
      });
      const data = (await resp.json()) as {
        ok?: boolean;
        code?: string;
        error?: string;
        summary?: string;
        writtenFiles?: string[];
      };
      if (!resp.ok || !data.ok) {
        setAiStatusMsg({
          ok: false,
          text: `[HTTP ${resp.status}${data.code ? ` · ${data.code}` : ''}] ${
            data.error || 'Error en el router /v1/ai.'
          }`,
        });
      } else {
        setAiStatusMsg({
          ok: true,
          text: `${data.summary} (${(data.writtenFiles || []).join(', ')})`,
        });
        setAiPrompt('');
        onSelectProject(selectedProject.id);
        const filesResp = await tugFetch(
          `/api/projects/${encodeURIComponent(selectedProject.id)}/files`,
        );
        const filesData = (await filesResp.json()) as {
          ok?: boolean;
          files?: string[];
        };
        if (filesData.ok) {
          setFiles(filesData.files || []);
          if (data.writtenFiles?.[0]) {
            setActiveFile(data.writtenFiles[0]);
          }
        }
      }
    } catch (err) {
      setAiStatusMsg({ ok: false, text: (err as Error).message });
    } finally {
      setAiRunning(false);
    }
  };

  const availableLanguages = useMemo(() => {
    const langs = Array.from(
      new Set(ghRepos.map((r) => r.language).filter(Boolean)),
    );
    return ['ALL', ...langs];
  }, [ghRepos]);

  const filteredRepos = useMemo(
    () => filterGithubRepos(ghRepos, ghQuery, ghLang),
    [ghRepos, ghQuery, ghLang],
  );

  return (
    <View style={styles.container}>
      {/* Card 1: New Application / GitHub Import */}
      <View style={styles.card}>
        <View style={styles.cardHeaderRow}>
          <Text style={styles.cardTitle}>Nueva Aplicación</Text>
          <View style={styles.modeToggle}>
            <TouchableOpacity
              onPress={() => setMode('scratch')}
              style={[
                styles.modeBtn,
                mode === 'scratch' && styles.modeBtnActive,
              ]}
            >
              <Text
                style={[
                  styles.modeBtnText,
                  mode === 'scratch' && styles.modeBtnTextActive,
                ]}
              >
                Desde cero
              </Text>
            </TouchableOpacity>
            <TouchableOpacity
              onPress={() => {
                setMode('github');
                if (ghRepos.length === 0) void fetchGithubRepos();
              }}
              style={[
                styles.modeBtn,
                mode === 'github' && styles.modeBtnActive,
              ]}
            >
              <Text
                style={[
                  styles.modeBtnText,
                  mode === 'github' && styles.modeBtnTextActive,
                ]}
              >
                GitHub
              </Text>
            </TouchableOpacity>
          </View>
        </View>

        {mode === 'scratch' ? (
          <View style={styles.formGap}>
            <View>
              <Text style={styles.label}>Nombre de la aplicación</Text>
              <TextInput
                value={appName}
                onChangeText={setAppName}
                placeholder="Ej. Control Flota VIP"
                placeholderTextColor="#525252"
                style={styles.input}
              />
            </View>

            <SelectField
              label="Objetivo"
              value={platform}
              onChange={(val) =>
                setPlatform(val as 'hybrid' | 'web' | 'android')
              }
              options={[
                { label: 'Web + Android (.APK / .AAB)', value: 'hybrid' },
                { label: 'Android Nativo / Capacitor', value: 'android' },
                { label: 'Aplicación Web Autónoma', value: 'web' },
              ]}
            />

            <View>
              <Text style={styles.label}>Package ID (opcional)</Text>
              <TextInput
                value={packageId}
                onChangeText={setPackageId}
                autoCapitalize="none"
                placeholder="com.tug777.miapp"
                placeholderTextColor="#525252"
                style={[styles.input, styles.mono]}
              />
            </View>

            <View>
              <Text style={styles.label}>
                Descripción / Especificación inicial
              </Text>
              <TextInput
                value={appDesc}
                onChangeText={setAppDesc}
                multiline
                numberOfLines={3}
                textAlignVertical="top"
                placeholder="Describe funcionalidades, pantallas o arquitectura..."
                placeholderTextColor="#525252"
                style={[styles.input, styles.textarea]}
              />
            </View>

            {createMsg ? (
              <Text style={styles.feedbackGold}>{createMsg}</Text>
            ) : null}

            <TouchableOpacity
              activeOpacity={0.85}
              disabled={creating}
              onPress={() => void handleCreateScratch()}
              style={[styles.goldBtnWrap, creating && styles.disabled]}
            >
              <LinearGradient
                colors={['#f3d97d', '#d4af37', '#9d741c']}
                start={{ x: 0, y: 0 }}
                end={{ x: 1, y: 1 }}
                style={styles.goldBtn}
              >
                <Ionicons name="add" size={16} color="#050505" />
                <Text style={styles.goldBtnText}>
                  {creating
                    ? 'Creando workspace...'
                    : 'Crear Proyecto en Workspace'}
                </Text>
              </LinearGradient>
            </TouchableOpacity>
          </View>
        ) : (
          <View style={styles.formGap}>
            <View style={styles.rowGap}>
              <TextInput
                value={ghUser}
                onChangeText={setGhUser}
                autoCapitalize="none"
                placeholder="tairipascacio-design"
                placeholderTextColor="#525252"
                style={[styles.input, { flex: 1 }]}
              />
              <TouchableOpacity
                activeOpacity={0.85}
                disabled={ghLoading}
                onPress={() => void fetchGithubRepos()}
                style={[styles.goldCompactWrap, ghLoading && styles.disabled]}
              >
                <LinearGradient
                  colors={['#f3d97d', '#d4af37', '#9d741c']}
                  style={styles.goldCompactBtn}
                >
                  <Text style={styles.goldCompactText}>
                    {ghLoading ? 'Buscando...' : 'Cargar Repos'}
                  </Text>
                </LinearGradient>
              </TouchableOpacity>
            </View>

            <View style={styles.searchWrap}>
              <Ionicons
                name="search"
                size={15}
                color="#737373"
                style={styles.searchIcon}
              />
              <TextInput
                value={ghQuery}
                onChangeText={setGhQuery}
                placeholder="Filtrar por nombre..."
                placeholderTextColor="#525252"
                style={[styles.input, { paddingLeft: 34 }]}
              />
            </View>

            <SelectField
              value={ghLang}
              onChange={setGhLang}
              options={availableLanguages.map((l) => ({
                label: l === 'ALL' ? 'Todos los lenguajes' : l,
                value: l,
              }))}
            />

            {ghError ? (
              <View style={styles.errorBox}>
                <Text style={styles.errorText}>{ghError}</Text>
              </View>
            ) : null}

            <View style={styles.repoList}>
              {ghLoading ? (
                <View style={styles.centerMsg}>
                  <ActivityIndicator size="small" color="#d4af37" />
                  <Text style={styles.mutedText}>
                    Consultando GitHub API para {ghUser}...
                  </Text>
                </View>
              ) : filteredRepos.length === 0 ? (
                <Text style={styles.emptyText}>
                  No se encontraron repositorios con el filtro actual.
                </Text>
              ) : (
                filteredRepos.map((repo) => (
                  <View key={repo.id} style={styles.repoRow}>
                    <View style={{ flex: 1 }}>
                      <Text style={styles.repoName} numberOfLines={1}>
                        {repo.name}
                      </Text>
                      <Text style={styles.repoMeta}>
                        {repo.language} · {repo.defaultBranch} · {repo.stars} ★
                      </Text>
                    </View>
                    <TouchableOpacity
                      onPress={() => void handleCloneRepo(repo)}
                      disabled={cloningRepo === repo.fullName}
                      style={[
                        styles.outlineGoldBtn,
                        cloningRepo === repo.fullName && styles.disabled,
                      ]}
                    >
                      <Ionicons name="git-branch" size={14} color="#d4af37" />
                      <Text style={styles.outlineGoldText}>
                        {cloningRepo === repo.fullName ? 'Clonando...' : 'Clonar'}
                      </Text>
                    </TouchableOpacity>
                  </View>
                ))
              )}
            </View>
          </View>
        )}
      </View>

      {/* Card 2: Project Manager List */}
      <View style={styles.card}>
        <View style={styles.cardHeaderRow}>
          <Text style={styles.cardTitle}>Gestor de Proyectos</Text>
          <Text style={[styles.mutedText, styles.mono]}>
            {projects.length} en workspace
          </Text>
        </View>

        {projects.length === 0 ? (
          <View style={styles.dashedBox}>
            <Text style={styles.emptyText}>
              Aún no hay proyectos en el workspace. Crea uno desde cero o clona
              un repositorio desde GitHub.
            </Text>
          </View>
        ) : (
          <View style={{ gap: 10 }}>
            {projects.map((proj) => {
              const isSelected = selectedProject?.id === proj.id;
              return (
                <TouchableOpacity
                  key={proj.id}
                  activeOpacity={0.85}
                  onPress={() => onSelectProject(proj.id)}
                  style={[
                    styles.projectItem,
                    isSelected && styles.projectItemActive,
                  ]}
                >
                  <View style={{ flex: 1 }}>
                    <Text style={styles.projectTitle} numberOfLines={1}>
                      {proj.name}
                    </Text>
                    <Text style={styles.projectMeta}>
                      v{proj.version} · {proj.platform.toUpperCase()} ·{' '}
                      {proj.source === 'github' ? 'GitHub' : 'Local'} ·{' '}
                      {proj.status}
                    </Text>
                  </View>
                  <View style={styles.quickActionRow}>
                    <TouchableOpacity
                      onPress={() => onQuickBuild(proj.id, 'web')}
                      style={styles.quickWebBtn}
                    >
                      <Text style={styles.quickWebText}>Web</Text>
                    </TouchableOpacity>
                    <TouchableOpacity
                      onPress={() => onQuickBuild(proj.id, 'apk')}
                      style={styles.quickApkBtn}
                    >
                      <Text style={styles.quickApkText}>.APK</Text>
                    </TouchableOpacity>
                  </View>
                </TouchableOpacity>
              );
            })}
          </View>
        )}
      </View>

      {/* Card 3: /v1/ai Code Orchestrator */}
      <View style={styles.card}>
        <View style={styles.cardHeaderCol}>
          <Text style={styles.cardTitle}>Orquestador de Código IA (/v1/ai)</Text>
          <Text style={styles.mutedText}>
            {selectedProject
              ? `Workspace activo: ${selectedProject.workspacePath}`
              : 'Selecciona o crea un proyecto para generar o modificar archivos'}
          </Text>
          {selectedProject ? (
            <View style={[styles.rowGap, { marginTop: 10 }]}>
              <TouchableOpacity
                onPress={() => onQuickBuild(selectedProject.id, 'apk')}
                style={styles.goldCompactWrap}
              >
                <LinearGradient
                  colors={['#f3d97d', '#d4af37', '#9d741c']}
                  style={styles.goldCompactBtn}
                >
                  <Ionicons name="hammer" size={14} color="#050505" />
                  <Text style={styles.goldCompactText}>Compilar .APK</Text>
                </LinearGradient>
              </TouchableOpacity>
              <TouchableOpacity
                onPress={() => onQuickBuild(selectedProject.id, 'aab')}
                style={styles.outlineGoldBtn}
              >
                <Text style={styles.outlineGoldText}>.AAB</Text>
              </TouchableOpacity>
            </View>
          ) : null}
        </View>

        <View style={styles.formGap}>
          <SelectField
            label="Modelo / Ruta:"
            value={aiProvider}
            onChange={(val) => setAiProvider(val as 'gemini' | 'custom')}
            options={[
              {
                label: `Gemini (${configuredGeminiModel} · .env)`,
                value: 'gemini',
              },
              {
                label: `Endpoint Propio (${configuredCustomModel})`,
                value: 'custom',
              },
            ]}
          />

          <TextInput
            value={aiPrompt}
            onChangeText={setAiPrompt}
            editable={Boolean(selectedProject)}
            multiline
            numberOfLines={3}
            textAlignVertical="top"
            placeholder={
              selectedProject
                ? 'Ej. Construye una pantalla de inicio con calculadora financiera en negro y dorado y guarda en index.html...'
                : 'Primero crea o clona un proyecto...'
            }
            placeholderTextColor="#525252"
            style={[
              styles.input,
              styles.textarea,
              !selectedProject && styles.disabled,
            ]}
          />

          <Text style={styles.hintText}>
            Cada cambio auto-inyecta la marca de agua tug777 obligatoria antes
            de compilar.
          </Text>

          <TouchableOpacity
            activeOpacity={0.85}
            disabled={!selectedProject || aiRunning || !aiPrompt.trim()}
            onPress={() => void handleAiScaffold()}
            style={[
              styles.goldBtnWrap,
              (!selectedProject || aiRunning || !aiPrompt.trim()) &&
                styles.disabled,
            ]}
          >
            <LinearGradient
              colors={['#f3d97d', '#d4af37', '#9d741c']}
              style={styles.goldBtn}
            >
              {aiRunning ? (
                <ActivityIndicator size="small" color="#050505" />
              ) : (
                <Ionicons name="sparkles" size={15} color="#050505" />
              )}
              <Text style={styles.goldBtnText}>
                {aiRunning
                  ? 'Orquestando código...'
                  : 'Generar / Modificar en Workspace'}
              </Text>
            </LinearGradient>
          </TouchableOpacity>

          {aiStatusMsg ? (
            <View
              style={aiStatusMsg.ok ? styles.successBox : styles.errorBox}
            >
              <Text
                style={aiStatusMsg.ok ? styles.successText : styles.errorText}
              >
                {aiStatusMsg.text}
              </Text>
            </View>
          ) : null}
        </View>
      </View>

      {/* Card 4: Workspace Files Inspector */}
      <View style={styles.card}>
        <View style={styles.cardHeaderRow}>
          <View style={styles.rowIconTitle}>
            <Ionicons name="code-slash" size={16} color="#d4af37" />
            <Text style={styles.cardTitle}>Archivos del Workspace</Text>
          </View>
          {selectedProject ? (
            <Text style={[styles.mutedText, styles.mono]} numberOfLines={1}>
              {selectedProject.packageId}
            </Text>
          ) : null}
        </View>

        {!selectedProject ? (
          <Text style={styles.emptyText}>Sin proyecto seleccionado.</Text>
        ) : (
          <View style={{ gap: 10 }}>
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={{ gap: 6 }}
            >
              {files.map((f) => (
                <TouchableOpacity
                  key={f}
                  onPress={() => setActiveFile(f)}
                  style={[
                    styles.fileChip,
                    activeFile === f && styles.fileChipActive,
                  ]}
                >
                  <Text
                    style={[
                      styles.fileChipText,
                      activeFile === f && styles.fileChipTextActive,
                    ]}
                  >
                    {f}
                  </Text>
                </TouchableOpacity>
              ))}
            </ScrollView>

            <View style={styles.codeBox}>
              <View style={styles.codeHeader}>
                <Text style={styles.codeHeaderTitle}>
                  {activeFile || 'Selecciona un archivo'}
                </Text>
                <Ionicons name="terminal" size={14} color="#737373" />
              </View>
              <ScrollView style={styles.codeScroll} nestedScrollEnabled>
                <Text style={styles.codeBody}>
                  {fileContent ||
                    '// Selecciona un archivo del árbol para inspeccionar su contenido'}
                </Text>
              </ScrollView>
            </View>
          </View>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    gap: 16,
  },
  card: {
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#070707',
    padding: 16,
  },
  cardHeaderRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 10,
    borderBottomWidth: 1,
    borderBottomColor: '#262626',
    paddingBottom: 12,
    marginBottom: 14,
  },
  cardHeaderCol: {
    borderBottomWidth: 1,
    borderBottomColor: '#262626',
    paddingBottom: 12,
    marginBottom: 14,
  },
  rowIconTitle: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  cardTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: '#fff3b0',
  },
  modeToggle: {
    flexDirection: 'row',
    backgroundColor: '#000000',
    borderRadius: 8,
    borderWidth: 1,
    borderColor: '#262626',
    padding: 3,
    gap: 4,
  },
  modeBtn: {
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 6,
  },
  modeBtnActive: {
    backgroundColor: '#d4af37',
  },
  modeBtnText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#a3a3a3',
  },
  modeBtnTextActive: {
    color: '#000000',
    fontWeight: '700',
  },
  formGap: {
    gap: 12,
  },
  rowGap: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  label: {
    marginBottom: 6,
    fontSize: 12,
    fontWeight: '500',
    color: '#d4d4d4',
  },
  input: {
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#000000',
    paddingHorizontal: 12,
    paddingVertical: 10,
    fontSize: 13,
    color: '#ffffff',
  },
  textarea: {
    minHeight: 80,
  },
  mono: {
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    fontSize: 12,
  },
  goldBtnWrap: {
    borderRadius: 10,
    overflow: 'hidden',
  },
  goldBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    paddingVertical: 12,
    paddingHorizontal: 16,
  },
  goldBtnText: {
    fontSize: 13,
    fontWeight: '700',
    color: '#050505',
  },
  goldCompactWrap: {
    borderRadius: 8,
    overflow: 'hidden',
  },
  goldCompactBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: 14,
    paddingVertical: 10,
  },
  goldCompactText: {
    fontSize: 12,
    fontWeight: '700',
    color: '#050505',
  },
  outlineGoldBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.5)',
    backgroundColor: '#0a0a0a',
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  outlineGoldText: {
    fontSize: 12,
    fontWeight: '700',
    color: '#d4af37',
  },
  searchWrap: {
    position: 'relative',
    justifyContent: 'center',
  },
  searchIcon: {
    position: 'absolute',
    left: 11,
    zIndex: 2,
  },
  repoList: {
    gap: 8,
  },
  repoRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: 'rgba(0,0,0,0.85)',
    padding: 12,
  },
  repoName: {
    fontSize: 13,
    fontWeight: '700',
    color: '#ffffff',
  },
  repoMeta: {
    marginTop: 2,
    fontSize: 11,
    color: '#a3a3a3',
  },
  projectItem: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: 'rgba(0,0,0,0.75)',
    padding: 12,
  },
  projectItemActive: {
    borderColor: '#d4af37',
    backgroundColor: '#0a0a0a',
  },
  projectTitle: {
    fontSize: 14,
    fontWeight: '700',
    color: '#ffffff',
  },
  projectMeta: {
    marginTop: 3,
    fontSize: 11,
    color: '#a3a3a3',
  },
  quickActionRow: {
    flexDirection: 'row',
    gap: 6,
  },
  quickWebBtn: {
    borderRadius: 6,
    borderWidth: 1,
    borderColor: '#404040',
    backgroundColor: '#000000',
    paddingHorizontal: 10,
    paddingVertical: 6,
  },
  quickWebText: {
    fontSize: 11,
    fontWeight: '600',
    color: '#e5e5e5',
  },
  quickApkBtn: {
    borderRadius: 6,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.5)',
    backgroundColor: '#000000',
    paddingHorizontal: 10,
    paddingVertical: 6,
  },
  quickApkText: {
    fontSize: 11,
    fontWeight: '700',
    color: '#d4af37',
  },
  fileChip: {
    borderRadius: 6,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#000000',
    paddingHorizontal: 10,
    paddingVertical: 6,
  },
  fileChipActive: {
    borderColor: '#d4af37',
    backgroundColor: 'rgba(212,175,55,0.18)',
  },
  fileChipText: {
    fontSize: 11,
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    color: '#a3a3a3',
  },
  fileChipTextActive: {
    color: '#fff3b0',
    fontWeight: '700',
  },
  codeBox: {
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#000000',
    overflow: 'hidden',
  },
  codeHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    backgroundColor: '#0a0a0a',
    borderBottomWidth: 1,
    borderBottomColor: '#262626',
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  codeHeaderTitle: {
    fontSize: 11,
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    color: '#d4af37',
  },
  codeScroll: {
    maxHeight: 240,
    padding: 12,
  },
  codeBody: {
    fontSize: 11,
    lineHeight: 17,
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    color: '#d4d4d4',
  },
  centerMsg: {
    alignItems: 'center',
    gap: 8,
    paddingVertical: 20,
  },
  dashedBox: {
    borderRadius: 10,
    borderWidth: 1,
    borderStyle: 'dashed',
    borderColor: '#262626',
    padding: 20,
  },
  emptyText: {
    textAlign: 'center',
    fontSize: 12,
    color: '#737373',
  },
  mutedText: {
    fontSize: 12,
    color: '#a3a3a3',
  },
  hintText: {
    fontSize: 11,
    color: '#737373',
  },
  feedbackGold: {
    fontSize: 12,
    color: '#fff3b0',
  },
  errorBox: {
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(244,63,94,0.4)',
    backgroundColor: 'rgba(76,5,25,0.4)',
    padding: 10,
  },
  errorText: {
    fontSize: 12,
    color: '#fecdd3',
  },
  successBox: {
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(16,185,129,0.4)',
    backgroundColor: 'rgba(6,78,59,0.35)',
    padding: 10,
  },
  successText: {
    fontSize: 12,
    color: '#a7f3d0',
  },
  disabled: {
    opacity: 0.45,
  },
});
