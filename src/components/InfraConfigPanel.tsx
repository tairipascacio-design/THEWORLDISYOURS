import { useEffect, useState } from 'react';
import {
  Platform,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { LinearGradient } from 'expo-linear-gradient';
import { SanitizedEnvStatus, TopologyStatus } from '../types/tug777';
import { getApiBaseUrl, setRuntimeApiBaseUrl, tugFetch } from '../utils/api';
import { SelectField } from './SelectField';

interface InfraConfigPanelProps {
  env: SanitizedEnvStatus | null;
  topology: TopologyStatus | null;
  onSaved: (env: SanitizedEnvStatus, topology: TopologyStatus) => void;
}

export function InfraConfigPanel({
  env,
  topology,
  onSaved,
}: InfraConfigPanelProps) {
  const [apiUrlOverride, setApiUrlOverride] = useState(getApiBaseUrl());
  const [form, setForm] = useState({
    PORT: '3000',
    EXEC_MODE: 'local',
    SSH_HOST: '',
    SSH_PORT: '22',
    SSH_USER: 'ubuntu',
    SSH_KEY_PATH: '',
    PB_HOST: '127.0.0.1',
    PB_PORT: '8091',
    PB_URL: 'http://127.0.0.1:8091',
    GEMINI_MODEL: 'gemini-2.5-flash',
    CUSTOM_AI_ENDPOINT: '',
    CUSTOM_AI_MODEL: 'warcore-local-v1',
    GITHUB_DEFAULT_USER: 'tairipascacio-design',
    GITHUB_TOKEN: '',
    KEYSTORE_PATH: '/opt/tug777-standalone/keys/tug777.keystore',
    KEYSTORE_ALIAS: 'tug777',
    KEYSTORE_PASS: '',
    KEY_PASS: '',
    WORKSPACE_DIR: '/opt/tug777-standalone/projects',
    PUBLIC_DOMAIN: '',
    ADMIN_USER: 'admin',
    ADMIN_PASSWORD: '',
    SESSION_SECRET: '',
  });
  const [saving, setSaving] = useState(false);
  const [generatingKs, setGeneratingKs] = useState(false);
  const [feedback, setFeedback] = useState<{ ok: boolean; text: string } | null>(
    null,
  );

  useEffect(() => {
    if (!env) return;
    setForm((prev) => ({
      ...prev,
      PORT: env.PORT,
      EXEC_MODE: env.EXEC_MODE,
      SSH_HOST: env.SSH_HOST,
      SSH_PORT: env.SSH_PORT,
      SSH_USER: env.SSH_USER,
      SSH_KEY_PATH: env.SSH_KEY_PATH,
      PB_HOST: env.PB_HOST,
      PB_PORT: env.PB_PORT,
      PB_URL: env.PB_URL,
      GEMINI_MODEL: env.GEMINI_MODEL || 'gemini-2.5-flash',
      CUSTOM_AI_ENDPOINT: env.CUSTOM_AI_ENDPOINT,
      CUSTOM_AI_MODEL: env.CUSTOM_AI_MODEL,
      GITHUB_DEFAULT_USER: env.GITHUB_DEFAULT_USER,
      GITHUB_TOKEN: env.maskedGithubToken || '',
      KEYSTORE_PATH: env.KEYSTORE_PATH,
      KEYSTORE_ALIAS: env.KEYSTORE_ALIAS,
      KEYSTORE_PASS: env.maskedKeystorePass || '',
      KEY_PASS: env.maskedKeyPass || '',
      WORKSPACE_DIR: env.WORKSPACE_DIR,
      PUBLIC_DOMAIN: env.PUBLIC_DOMAIN,
      ADMIN_USER: env.ADMIN_USER || 'admin',
      ADMIN_PASSWORD: env.maskedAdminPassword || '',
      SESSION_SECRET: env.maskedSessionSecret || '',
    }));
  }, [env]);

  const handleSave = async () => {
    setSaving(true);
    setFeedback(null);
    try {
      if (apiUrlOverride.trim()) {
        await setRuntimeApiBaseUrl(apiUrlOverride.trim());
      }
      const resp = await tugFetch('/api/infra/env', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(form),
      });
      const data = (await resp.json()) as {
        ok?: boolean;
        error?: string;
        env?: SanitizedEnvStatus;
        topology?: TopologyStatus;
      };
      if (!data.ok || !data.env || !data.topology) {
        setFeedback({
          ok: false,
          text: data.error || 'Error guardando .env en disco.',
        });
      } else {
        onSaved(data.env, data.topology);
        setFeedback({
          ok: true,
          text: `Archivo .env guardado en disco con permisos ${
            data.env.envFilePermissions || '600'
          }.`,
        });
      }
    } catch (err) {
      setFeedback({ ok: false, text: (err as Error).message });
    } finally {
      setSaving(false);
    }
  };

  const handleGenerateKeystore = async () => {
    setGeneratingKs(true);
    setFeedback(null);
    try {
      const resp = await tugFetch('/api/infra/keystore/generate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({}),
      });
      const data = (await resp.json()) as {
        ok?: boolean;
        error?: string;
        topology?: TopologyStatus;
      };
      if (!data.ok || !data.topology) {
        setFeedback({
          ok: false,
          text: data.error || 'No se pudo generar el keystore.',
        });
      } else if (env) {
        onSaved(env, data.topology);
        setFeedback({
          ok: true,
          text: 'Keystore tug777 generado (chmod 400) y verificado en disco.',
        });
      }
    } catch (err) {
      setFeedback({ ok: false, text: (err as Error).message });
    } finally {
      setGeneratingKs(false);
    }
  };

  return (
    <View style={styles.card}>
      <View style={styles.headerBorder}>
        <Text style={styles.cardTitle}>
          Persistencia de Infraestructura y Credenciales (.env · 600)
        </Text>
        <Text style={styles.subtitle}>
          Los secretos se muestran enmascarados (****xxxx) y solo se sobrescriben
          si ingresas un valor nuevo.
        </Text>
        <View style={styles.envBadge}>
          <Ionicons name="lock-closed" size={13} color="#d4af37" />
          <Text style={[styles.mutedText, styles.mono]}>
            {env?.envFileExists
              ? `.env activo (chmod ${env.envFilePermissions || '600'})`
              : 'Se creará .env al guardar'}
          </Text>
        </View>
      </View>

      <View style={styles.formGap}>
        <EnvInput
          label="EXPO_PUBLIC_API_URL (Endpoint móvil)"
          value={apiUrlOverride}
          onChangeText={setApiUrlOverride}
          placeholder="https://apps.tudominio.com"
        />

        <SelectField
          label="EXEC_MODE (Servidor Ubuntu)"
          value={form.EXEC_MODE}
          onChange={(val) => setForm({ ...form, EXEC_MODE: val })}
          options={[
            { label: 'local (Ubuntu directo)', value: 'local' },
            { label: 'ssh (Ubuntu remoto)', value: 'ssh' },
          ]}
        />

        <EnvInput
          label="WORKSPACE_DIR"
          value={form.WORKSPACE_DIR}
          onChangeText={(v) => setForm({ ...form, WORKSPACE_DIR: v })}
        />
        <EnvInput
          label="PUBLIC_DOMAIN (QR y enlaces)"
          value={form.PUBLIC_DOMAIN}
          onChangeText={(v) => setForm({ ...form, PUBLIC_DOMAIN: v })}
          placeholder="https://apps.tudominio.com"
        />
        <EnvInput
          label="PB_HOST (Solo localhost)"
          value={form.PB_HOST}
          onChangeText={(v) => setForm({ ...form, PB_HOST: v })}
        />
        <EnvInput
          label="PB_PORT (PocketBase)"
          value={form.PB_PORT}
          onChangeText={(v) => setForm({ ...form, PB_PORT: v })}
        />
        <EnvInput
          label="PB_URL"
          value={form.PB_URL}
          onChangeText={(v) => setForm({ ...form, PB_URL: v })}
        />
        <EnvInput
          label="GEMINI_MODEL (Router /v1/ai)"
          value={form.GEMINI_MODEL}
          onChangeText={(v) => setForm({ ...form, GEMINI_MODEL: v })}
          placeholder="gemini-2.5-flash"
        />
        <EnvInput
          label="CUSTOM_AI_ENDPOINT (ej. warcore-local-v1)"
          value={form.CUSTOM_AI_ENDPOINT}
          onChangeText={(v) => setForm({ ...form, CUSTOM_AI_ENDPOINT: v })}
          placeholder="http://127.0.0.1:11434/v1/chat/completions"
        />
        <EnvInput
          label="CUSTOM_AI_MODEL"
          value={form.CUSTOM_AI_MODEL}
          onChangeText={(v) => setForm({ ...form, CUSTOM_AI_MODEL: v })}
        />
        <EnvInput
          label="GITHUB_DEFAULT_USER"
          value={form.GITHUB_DEFAULT_USER}
          onChangeText={(v) => setForm({ ...form, GITHUB_DEFAULT_USER: v })}
        />
        <EnvInput
          label="GITHUB_TOKEN (repos privados / cuota)"
          value={form.GITHUB_TOKEN}
          onChangeText={(v) => setForm({ ...form, GITHUB_TOKEN: v })}
          placeholder={env?.maskedGithubToken || 'ghp_...'}
          secureTextEntry
        />

        <View style={styles.sectionDivider}>
          <EnvInput
            label="ADMIN_USER"
            value={form.ADMIN_USER}
            onChangeText={(v) => setForm({ ...form, ADMIN_USER: v })}
          />
          <EnvInput
            label="ADMIN_PASSWORD"
            value={form.ADMIN_PASSWORD}
            onChangeText={(v) => setForm({ ...form, ADMIN_PASSWORD: v })}
            placeholder={env?.maskedAdminPassword || 'Nueva contraseña admin'}
            secureTextEntry
          />
          <EnvInput
            label="SESSION_SECRET"
            value={form.SESSION_SECRET}
            onChangeText={(v) => setForm({ ...form, SESSION_SECRET: v })}
            placeholder={env?.maskedSessionSecret || 'Secreto HMAC de sesión'}
            secureTextEntry
          />
        </View>

        {form.EXEC_MODE === 'ssh' ? (
          <View style={styles.sectionDivider}>
            <EnvInput
              label="SSH_HOST"
              value={form.SSH_HOST}
              onChangeText={(v) => setForm({ ...form, SSH_HOST: v })}
              placeholder="192.168.1.50"
            />
            <EnvInput
              label="SSH_PORT"
              value={form.SSH_PORT}
              onChangeText={(v) => setForm({ ...form, SSH_PORT: v })}
            />
            <EnvInput
              label="SSH_USER"
              value={form.SSH_USER}
              onChangeText={(v) => setForm({ ...form, SSH_USER: v })}
            />
            <EnvInput
              label="SSH_KEY_PATH"
              value={form.SSH_KEY_PATH}
              onChangeText={(v) => setForm({ ...form, SSH_KEY_PATH: v })}
              placeholder="/root/.ssh/id_ed25519"
            />
          </View>
        ) : null}

        <View style={styles.sectionDivider}>
          <EnvInput
            label="KEYSTORE_PATH"
            value={form.KEYSTORE_PATH}
            onChangeText={(v) => setForm({ ...form, KEYSTORE_PATH: v })}
          />
          <EnvInput
            label="KEYSTORE_ALIAS"
            value={form.KEYSTORE_ALIAS}
            onChangeText={(v) => setForm({ ...form, KEYSTORE_ALIAS: v })}
          />
          <EnvInput
            label="KEYSTORE_PASS"
            value={form.KEYSTORE_PASS}
            onChangeText={(v) => setForm({ ...form, KEYSTORE_PASS: v })}
            placeholder={env?.maskedKeystorePass || 'Contraseña keystore'}
            secureTextEntry
          />
          <EnvInput
            label="KEY_PASS"
            value={form.KEY_PASS}
            onChangeText={(v) => setForm({ ...form, KEY_PASS: v })}
            placeholder={env?.maskedKeyPass || 'Contraseña alias'}
            secureTextEntry
          />
        </View>

        <View style={styles.geminiStatusBox}>
          <Ionicons
            name="shield-checkmark"
            size={16}
            color={env?.hasGeminiKey ? '#34d399' : '#fcd34d'}
          />
          <View style={{ flex: 1 }}>
            <Text style={styles.geminiStatusText}>
              Gemini API (servidor):{' '}
              {env?.hasGeminiKey
                ? `Configurada · Modelo ${env.GEMINI_MODEL}`
                : 'Pendiente en entorno del servidor'}
            </Text>
            <Text style={[styles.mutedText, styles.mono]}>
              Workspace efectivo: {env?.RESOLVED_WORKSPACE_DIR || '—'}
            </Text>
          </View>
        </View>

        {feedback ? (
          <View style={feedback.ok ? styles.successBox : styles.errorBox}>
            <Text style={feedback.ok ? styles.successText : styles.errorText}>
              {feedback.text}
            </Text>
          </View>
        ) : null}

        <View style={styles.actionsCol}>
          <TouchableOpacity
            onPress={() => void handleGenerateKeystore()}
            disabled={generatingKs}
            style={[styles.outlineGoldBtn, generatingKs && styles.disabled]}
          >
            <Ionicons name="key-outline" size={15} color="#d4af37" />
            <Text style={styles.outlineGoldText}>
              {generatingKs
                ? 'Generando Keystore...'
                : topology?.keystore.existsOnDisk
                  ? 'Regenerar Keystore tug777'
                  : 'Generar Keystore tug777 en Disco'}
            </Text>
          </TouchableOpacity>

          <TouchableOpacity
            activeOpacity={0.85}
            disabled={saving}
            onPress={() => void handleSave()}
            style={[styles.goldBtnWrap, saving && styles.disabled]}
          >
            <LinearGradient
              colors={['#f3d97d', '#d4af37', '#9d741c']}
              style={styles.goldBtn}
            >
              <Ionicons name="save-outline" size={16} color="#050505" />
              <Text style={styles.goldBtnText}>
                {saving ? 'Guardando...' : 'Guardar en .env (600)'}
              </Text>
            </LinearGradient>
          </TouchableOpacity>
        </View>
      </View>
    </View>
  );
}

function EnvInput({
  label,
  value,
  onChangeText,
  placeholder,
  secureTextEntry = false,
}: {
  label: string;
  value: string;
  onChangeText: (val: string) => void;
  placeholder?: string;
  secureTextEntry?: boolean;
}) {
  return (
    <View>
      <Text style={styles.label}>{label}</Text>
      <TextInput
        value={value}
        onChangeText={onChangeText}
        placeholder={placeholder}
        placeholderTextColor="#525252"
        secureTextEntry={secureTextEntry}
        autoCapitalize="none"
        autoCorrect={false}
        style={styles.input}
      />
    </View>
  );
}

const styles = StyleSheet.create({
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
  cardTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: '#fff3b0',
  },
  subtitle: {
    marginTop: 6,
    fontSize: 12,
    lineHeight: 17,
    color: '#a3a3a3',
  },
  envBadge: {
    marginTop: 10,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  formGap: {
    gap: 12,
  },
  sectionDivider: {
    borderTopWidth: 1,
    borderTopColor: '#262626',
    paddingTop: 14,
    gap: 12,
  },
  label: {
    marginBottom: 5,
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
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    fontSize: 12,
    color: '#ffffff',
  },
  mono: {
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    fontSize: 11,
  },
  mutedText: {
    fontSize: 11,
    color: '#a3a3a3',
  },
  geminiStatusBox: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#000000',
    padding: 12,
  },
  geminiStatusText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#e5e5e5',
    marginBottom: 2,
  },
  actionsCol: {
    gap: 10,
    marginTop: 4,
  },
  outlineGoldBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.45)',
    backgroundColor: '#000000',
    paddingVertical: 12,
    paddingHorizontal: 14,
  },
  outlineGoldText: {
    fontSize: 12,
    fontWeight: '700',
    color: '#d4af37',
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
    paddingVertical: 13,
    paddingHorizontal: 16,
  },
  goldBtnText: {
    fontSize: 14,
    fontWeight: '700',
    color: '#050505',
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
