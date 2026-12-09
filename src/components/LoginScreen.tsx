import { useState } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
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
import { GoldParticlesCanvas } from './GoldParticlesCanvas';
import { TugBanner } from './TugBrandMarks';
import {
  getApiBaseUrl,
  setMemorySessionToken,
  setRuntimeApiBaseUrl,
  tugFetch,
} from '../utils/api';

interface LoginScreenProps {
  needsSetup: boolean;
  onAuthenticated: (user: string) => void;
}

export function LoginScreen({ needsSetup, onAuthenticated }: LoginScreenProps) {
  const [serverUrl, setServerUrl] = useState(getApiBaseUrl());
  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async () => {
    setLoading(true);
    setError(null);
    try {
      const cleanUrl = serverUrl.trim().replace(/\/+$/, '');
      if (!cleanUrl) {
        setError('Configura la URL del servidor (EXPO_PUBLIC_API_URL) para conectar.');
        setLoading(false);
        return;
      }
      await setRuntimeApiBaseUrl(cleanUrl);

      const endpoint = needsSetup ? '/api/auth/setup' : '/api/auth/login';
      const resp = await tugFetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          username: username.trim(),
          password,
        }),
      });
      const data = (await resp.json()) as {
        ok?: boolean;
        error?: string;
        sessionToken?: string;
        user?: string;
      };
      if (!data.ok) {
        setError(data.error || 'No se pudo iniciar sesión.');
      } else {
        if (data.sessionToken) {
          await setMemorySessionToken(data.sessionToken);
        }
        onAuthenticated(data.user || username.trim());
      }
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <KeyboardAvoidingView
      style={styles.root}
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
    >
      <GoldParticlesCanvas density={28} />

      <ScrollView
        contentContainerStyle={styles.scrollContent}
        keyboardShouldPersistTaps="handled"
      >
        <View style={styles.card}>
          <TugBanner height={144} style={styles.cardBanner} />

          <View style={styles.cardBody}>
            <View style={styles.brandHeader}>
              <Text style={styles.brandTitle}>TUG777</Text>
              <Text style={styles.brandSubtitle}>
                PLATFORM APPS • ACCESO PROTEGIDO
              </Text>
            </View>

            {needsSetup && (
              <View style={styles.setupNotice}>
                <Ionicons name="shield-checkmark" size={16} color="#d4af37" />
                <Text style={styles.setupNoticeText}>
                  Primer acceso detectado sin ADMIN_PASSWORD en .env. Define tus
                  credenciales iniciales para bloquear el panel.
                </Text>
              </View>
            )}

            <View style={styles.fieldGroup}>
              <Text style={styles.label}>Servidor API (EXPO_PUBLIC_API_URL)</Text>
              <TextInput
                value={serverUrl}
                onChangeText={setServerUrl}
                autoCapitalize="none"
                autoCorrect={false}
                keyboardType="url"
                placeholder="https://tu-servidor-tug777.com"
                placeholderTextColor="#525252"
                style={[styles.input, styles.monoInput]}
              />
            </View>

            <View style={styles.fieldGroup}>
              <Text style={styles.label}>Usuario administrador</Text>
              <TextInput
                value={username}
                onChangeText={setUsername}
                autoCapitalize="none"
                autoCorrect={false}
                placeholder="admin"
                placeholderTextColor="#525252"
                style={styles.input}
              />
            </View>

            <View style={styles.fieldGroup}>
              <Text style={styles.label}>Contraseña</Text>
              <TextInput
                value={password}
                onChangeText={setPassword}
                secureTextEntry
                placeholder={needsSetup ? 'Mínimo 6 caracteres' : '••••••••'}
                placeholderTextColor="#525252"
                style={styles.input}
              />
            </View>

            {error && (
              <View style={styles.errorBox}>
                <Text style={styles.errorText}>{error}</Text>
              </View>
            )}

            <TouchableOpacity
              activeOpacity={0.85}
              disabled={loading}
              onPress={() => void handleSubmit()}
              style={[styles.submitWrapper, loading && styles.disabled]}
            >
              <LinearGradient
                colors={['#f3d97d', '#d4af37', '#9d741c']}
                start={{ x: 0, y: 0 }}
                end={{ x: 1, y: 1 }}
                style={styles.submitBtn}
              >
                {loading ? (
                  <ActivityIndicator size="small" color="#050505" />
                ) : (
                  <Ionicons
                    name={needsSetup ? 'lock-closed' : 'log-in'}
                    size={16}
                    color="#050505"
                  />
                )}
                <Text style={styles.submitText}>
                  {needsSetup
                    ? loading
                      ? 'Guardando acceso...'
                      : 'Configurar Acceso y Entrar'
                    : loading
                      ? 'Verificando...'
                      : 'Entrar al Panel TUG777'}
                </Text>
              </LinearGradient>
            </TouchableOpacity>
          </View>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  root: {
    flex: 1,
    backgroundColor: '#000000',
  },
  scrollContent: {
    flexGrow: 1,
    justifyContent: 'center',
    paddingHorizontal: 16,
    paddingVertical: 32,
  },
  card: {
    width: '100%',
    maxWidth: 440,
    alignSelf: 'center',
    borderRadius: 16,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.4)',
    backgroundColor: '#070707',
    overflow: 'hidden',
  },
  cardBanner: {
    borderRadius: 0,
    borderWidth: 0,
    borderBottomWidth: 1,
    borderBottomColor: 'rgba(212,175,55,0.3)',
  },
  cardBody: {
    padding: 22,
  },
  brandHeader: {
    alignItems: 'center',
    marginBottom: 22,
  },
  brandTitle: {
    fontSize: 30,
    fontWeight: '900',
    fontStyle: 'italic',
    letterSpacing: 4,
    color: '#d4af37',
  },
  brandSubtitle: {
    marginTop: 4,
    fontSize: 10,
    fontWeight: '600',
    letterSpacing: 2.2,
    color: 'rgba(212,175,55,0.85)',
  },
  setupNotice: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 10,
    marginBottom: 16,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.4)',
    backgroundColor: 'rgba(0,0,0,0.85)',
    padding: 12,
  },
  setupNoticeText: {
    flex: 1,
    fontSize: 12,
    lineHeight: 17,
    color: '#fff3b0',
  },
  fieldGroup: {
    marginBottom: 14,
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
    paddingHorizontal: 13,
    paddingVertical: 11,
    fontSize: 14,
    color: '#ffffff',
  },
  monoInput: {
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    fontSize: 12,
  },
  errorBox: {
    marginBottom: 14,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: 'rgba(244,63,94,0.4)',
    backgroundColor: 'rgba(76,5,25,0.4)',
    paddingHorizontal: 12,
    paddingVertical: 10,
  },
  errorText: {
    fontSize: 12,
    color: '#fecdd3',
  },
  submitWrapper: {
    marginTop: 4,
    borderRadius: 10,
    overflow: 'hidden',
  },
  submitBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    paddingVertical: 13,
    paddingHorizontal: 16,
  },
  submitText: {
    fontSize: 14,
    fontWeight: '700',
    color: '#050505',
  },
  disabled: {
    opacity: 0.5,
  },
});
