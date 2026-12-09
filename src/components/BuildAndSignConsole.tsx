import { useEffect, useRef, useState } from 'react';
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
  BuildRecord,
  formatBytes,
  LogEntry,
  ProjectRecord,
} from '../types/tug777';
import { tugFetch } from '../utils/api';
import { SelectField } from './SelectField';

interface BuildAndSignConsoleProps {
  projects: ProjectRecord[];
  selectedProjectId: string | null;
  builds: BuildRecord[];
  logs: LogEntry[];
  onTriggerBuild: (
    projectId: string,
    target: 'web' | 'apk' | 'aab',
    version: string,
  ) => void;
  onProjectUpdated: (project: ProjectRecord) => void;
  onInspectDelivery: (buildId: string) => void;
}

export function BuildAndSignConsole({
  projects,
  selectedProjectId,
  builds,
  logs,
  onTriggerBuild,
  onProjectUpdated,
  onInspectDelivery,
}: BuildAndSignConsoleProps) {
  const [projectId, setProjectId] = useState<string>(
    selectedProjectId || projects[0]?.id || '',
  );
  const [target, setTarget] = useState<'web' | 'apk' | 'aab'>('web');
  const [version, setVersion] = useState('1.0.0');

  const [hubBaseUrl, setHubBaseUrl] = useState('');
  const [hubAppId, setHubAppId] = useState('');
  const [hubSaving, setHubSaving] = useState(false);
  const [hubFeedback, setHubFeedback] = useState<{
    ok: boolean;
    text: string;
  } | null>(null);

  const consoleScrollRef = useRef<ScrollView | null>(null);

  const hasActiveBuild = builds.some(
    (b) => b.status === 'running' || b.status === 'queued',
  );
  const queuedCount = builds.filter((b) => b.status === 'queued').length;

  useEffect(() => {
    if (selectedProjectId) {
      setProjectId(selectedProjectId);
    } else if (!projectId && projects[0]) {
      setProjectId(projects[0].id);
    }
  }, [selectedProjectId, projects, projectId]);

  useEffect(() => {
    const activeProj = projects.find((p) => p.id === projectId);
    if (activeProj) {
      setVersion(activeProj.version || '1.0.0');
      setHubBaseUrl(activeProj.hubBaseUrl || '');
      setHubAppId(activeProj.hubAppId || '');
      setHubFeedback(null);
    }
  }, [projectId, projects]);

  useEffect(() => {
    consoleScrollRef.current?.scrollToEnd({ animated: true });
  }, [logs.length]);

  const handleSubmitBuild = () => {
    if (!projectId) return;
    onTriggerBuild(projectId, target, version.trim() || '1.0.0');
  };

  const handleSaveHub = async () => {
    if (!projectId) return;
    setHubSaving(true);
    setHubFeedback(null);
    try {
      const resp = await tugFetch(
        `/api/projects/${encodeURIComponent(projectId)}/hub`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            hubBaseUrl: hubBaseUrl.trim(),
            hubAppId: hubAppId.trim(),
          }),
        },
      );
      const data = (await resp.json()) as {
        ok?: boolean;
        error?: string;
        project?: ProjectRecord;
      };
      if (data.ok && data.project) {
        onProjectUpdated(data.project);
        setHubFeedback({
          ok: true,
          text:
            data.project.hubBaseUrl && data.project.hubAppId
              ? 'Conexión al Hub guardada. Se inyectará en la próxima compilación.'
              : 'Conexión al Hub desactivada para este proyecto.',
        });
      } else {
        setHubFeedback({
          ok: false,
          text: data.error || 'Error guardando configuración del Hub.',
        });
      }
    } catch (err) {
      setHubFeedback({ ok: false, text: (err as Error).message });
    } finally {
      setHubSaving(false);
    }
  };

  return (
    <View style={styles.container}>
      {/* Compiler Controls */}
      <View style={styles.card}>
        <View style={styles.headerBorder}>
          <View style={styles.titleRow}>
            <Text style={styles.cardTitle}>
              Motor de Compilación, Sello y Firma
            </Text>
            {hasActiveBuild ? (
              <View style={styles.queueBadge}>
                <ActivityIndicator size="small" color="#d4af37" />
                <Text style={styles.queueText}>
                  Cola: 1 activa
                  {queuedCount > 0 ? ` · ${queuedCount} en espera` : ''}
                </Text>
              </View>
            ) : null}
          </View>
          <Text style={styles.subtitle}>
            Inyecta metadatos TUG777, marca de agua tug777 y firma zipalign +
            apksigner v2/v3 (.APK) o jarsigner (.AAB) en cola secuencial.
          </Text>
        </View>

        <View style={styles.formGap}>
          <SelectField
            label="Proyecto objetivo"
            value={projectId}
            onChange={setProjectId}
            placeholder="Sin proyectos disponibles"
            options={projects.map((p) => ({
              label: `${p.name} (${p.packageId})`,
              value: p.id,
            }))}
          />

          <SelectField
            label="Formato de salida"
            value={target}
            onChange={(val) => setTarget(val as 'web' | 'apk' | 'aab')}
            options={[
              { label: 'Bundle Web (.ZIP)', value: 'web' },
              { label: 'Android Instalable (.APK)', value: 'apk' },
              { label: 'Google Play Bundle (.AAB)', value: 'aab' },
            ]}
          />

          <View>
            <Text style={styles.label}>
              Versión (versionCode auto-incrementa)
            </Text>
            <TextInput
              value={version}
              onChangeText={setVersion}
              placeholder="1.0.0"
              placeholderTextColor="#525252"
              style={[styles.input, styles.mono]}
            />
          </View>

          <TouchableOpacity
            activeOpacity={0.85}
            disabled={!projectId}
            onPress={handleSubmitBuild}
            style={[styles.goldBtnWrap, !projectId && styles.disabled]}
          >
            <LinearGradient
              colors={['#f3d97d', '#d4af37', '#9d741c']}
              style={styles.goldBtn}
            >
              <Ionicons name="hammer" size={16} color="#050505" />
              <Text style={styles.goldBtnText}>
                {hasActiveBuild
                  ? 'Encolar Compilación TUG777'
                  : 'Iniciar Compilación TUG777'}
              </Text>
            </LinearGradient>
          </TouchableOpacity>
        </View>
      </View>

      {/* Optional Centralized Hub Connection */}
      <View style={styles.card}>
        <View style={styles.headerBorder}>
          <View style={styles.rowIconTitle}>
            <Ionicons name="link" size={16} color="#d4af37" />
            <Text style={styles.sectionTitle}>
              Conexión Opcional al Hub Centralizado
            </Text>
          </View>
          <Text style={styles.subtitle}>
            Si ambos campos están definidos, el pipeline inyecta la consulta
            ligera a /api/public/verificar-licencia sin bloquear la app.
          </Text>
        </View>

        <View style={styles.formGap}>
          <View>
            <Text style={styles.label}>HUB_BASE_URL</Text>
            <TextInput
              value={hubBaseUrl}
              onChangeText={setHubBaseUrl}
              autoCapitalize="none"
              keyboardType="url"
              placeholder="https://hub.tudominio.com"
              placeholderTextColor="#525252"
              style={[styles.input, styles.mono]}
            />
          </View>

          <View style={styles.rowGap}>
            <View style={{ flex: 1 }}>
              <Text style={styles.label}>HUB_APP_ID</Text>
              <TextInput
                value={hubAppId}
                onChangeText={setHubAppId}
                autoCapitalize="none"
                placeholder="app_tug777_001"
                placeholderTextColor="#525252"
                style={[styles.input, styles.mono]}
              />
            </View>
            <TouchableOpacity
              disabled={!projectId || hubSaving}
              onPress={() => void handleSaveHub()}
              style={[
                styles.outlineGoldBtn,
                { marginTop: 20 },
                (!projectId || hubSaving) && styles.disabled,
              ]}
            >
              <Text style={styles.outlineGoldText}>
                {hubSaving ? 'Guardando...' : 'Guardar Hub'}
              </Text>
            </TouchableOpacity>
          </View>

          {hubFeedback ? (
            <Text
              style={
                hubFeedback.ok ? styles.feedbackGold : styles.feedbackError
              }
            >
              {hubFeedback.text}
            </Text>
          ) : null}
        </View>
      </View>

      {/* Live Streaming Console */}
      <View style={styles.card}>
        <View style={styles.headerRow}>
          <View style={styles.rowIconTitle}>
            <Ionicons name="terminal" size={16} color="#d4af37" />
            <Text style={styles.sectionTitle}>
              Consola de Streaming en Tiempo Real
            </Text>
          </View>
          <Text style={[styles.mutedText, styles.mono]}>
            {logs.length} líneas
          </Text>
        </View>

        <ScrollView
          ref={consoleScrollRef}
          style={styles.consoleBox}
          nestedScrollEnabled
        >
          {logs.length === 0 ? (
            <Text style={styles.consoleEmpty}>
              Esperando comandos de clonación, orquestación IA, compilación o
              firma...
            </Text>
          ) : (
            logs.map((entry) => {
              const color =
                entry.level === 'error'
                  ? '#fb7185'
                  : entry.level === 'warn'
                    ? '#fcd34d'
                    : entry.level === 'success'
                      ? '#34d399'
                      : entry.level === 'cmd'
                        ? '#fff3b0'
                        : '#d4d4d4';
              return (
                <Text key={entry.id} style={styles.logLine}>
                  <Text style={styles.logTime}>
                    {new Date(entry.timestamp).toLocaleTimeString()}{' '}
                  </Text>
                  <Text style={[styles.logMsg, { color }]}>
                    {entry.message}
                  </Text>
                </Text>
              );
            })
          )}
        </ScrollView>
      </View>

      {/* Build History */}
      <View style={styles.card}>
        <View style={styles.headerRow}>
          <Text style={styles.sectionTitle}>Historial de Compilaciones</Text>
          <Text style={[styles.mutedText, styles.mono]}>
            {builds.length} registros
          </Text>
        </View>

        {builds.length === 0 ? (
          <Text style={styles.emptyText}>
            Todavía no se ha ejecutado ninguna compilación.
          </Text>
        ) : (
          <View style={{ gap: 10 }}>
            {builds.map((b) => {
              const statusLabel =
                b.status === 'queued'
                  ? 'En cola'
                  : b.status === 'running'
                    ? 'Compilando...'
                    : b.signed
                      ? 'Firmado'
                      : b.status === 'requires_sdk'
                        ? 'Bundle SDK'
                        : b.status === 'failed'
                          ? 'Error'
                          : 'Completado';
              const statusColor =
                b.signed || b.status === 'completed'
                  ? '#34d399'
                  : b.status === 'failed'
                    ? '#fb7185'
                    : '#fcd34d';

              return (
                <View key={b.id} style={styles.buildRow}>
                  <View style={{ flex: 1 }}>
                    <Text style={styles.buildName}>{b.projectName}</Text>
                    <Text style={styles.buildMeta}>
                      {b.target.toUpperCase()} · v{b.version}
                      {b.versionCode ? ` (code ${b.versionCode})` : ''} ·{' '}
                      {formatBytes(b.fileSizeBytes)}
                    </Text>
                    <Text style={[styles.buildStatus, { color: statusColor }]}>
                      {statusLabel}
                    </Text>
                  </View>

                  {b.downloadUrl ? (
                    <TouchableOpacity
                      onPress={() => onInspectDelivery(b.id)}
                      style={styles.deliveryLinkBtn}
                    >
                      <Text style={styles.deliveryLinkText}>
                        {b.target === 'apk' ? 'Tarjeta / QR' : 'Ver entrega'}
                      </Text>
                      <Ionicons
                        name="open-outline"
                        size={13}
                        color="#d4af37"
                      />
                    </TouchableOpacity>
                  ) : null}
                </View>
              );
            })}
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
  headerBorder: {
    borderBottomWidth: 1,
    borderBottomColor: '#262626',
    paddingBottom: 12,
    marginBottom: 14,
  },
  headerRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    borderBottomWidth: 1,
    borderBottomColor: '#262626',
    paddingBottom: 12,
    marginBottom: 12,
  },
  titleRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 8,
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
  sectionTitle: {
    fontSize: 14,
    fontWeight: '700',
    color: '#ffffff',
  },
  subtitle: {
    marginTop: 6,
    fontSize: 12,
    lineHeight: 17,
    color: '#a3a3a3',
  },
  queueBadge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    borderRadius: 6,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.4)',
    backgroundColor: '#000000',
    paddingHorizontal: 8,
    paddingVertical: 4,
  },
  queueText: {
    fontSize: 11,
    color: '#d4af37',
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
  outlineGoldBtn: {
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.5)',
    backgroundColor: '#000000',
    paddingHorizontal: 14,
    paddingVertical: 11,
  },
  outlineGoldText: {
    fontSize: 12,
    fontWeight: '700',
    color: '#d4af37',
  },
  consoleBox: {
    height: 240,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#000000',
    padding: 12,
  },
  consoleEmpty: {
    fontSize: 12,
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    color: '#737373',
  },
  logLine: {
    marginBottom: 4,
    fontSize: 11,
    lineHeight: 16,
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
  },
  logTime: {
    color: '#525252',
  },
  logMsg: {
    color: '#d4d4d4',
  },
  buildRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#1f1f1f',
    backgroundColor: '#000000',
    padding: 12,
  },
  buildName: {
    fontSize: 13,
    fontWeight: '700',
    color: '#ffffff',
  },
  buildMeta: {
    marginTop: 2,
    fontSize: 11,
    color: '#a3a3a3',
  },
  buildStatus: {
    marginTop: 4,
    fontSize: 11,
    fontWeight: '700',
  },
  deliveryLinkBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.4)',
    paddingHorizontal: 10,
    paddingVertical: 7,
  },
  deliveryLinkText: {
    fontSize: 12,
    fontWeight: '700',
    color: '#d4af37',
  },
  mutedText: {
    fontSize: 12,
    color: '#a3a3a3',
  },
  emptyText: {
    paddingVertical: 16,
    textAlign: 'center',
    fontSize: 12,
    color: '#737373',
  },
  feedbackGold: {
    fontSize: 12,
    color: '#fff3b0',
  },
  feedbackError: {
    fontSize: 12,
    color: '#fda4af',
  },
  disabled: {
    opacity: 0.45,
  },
});
