import { useEffect, useState } from 'react';
import {
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import * as Clipboard from 'expo-clipboard';
import * as Linking from 'expo-linking';
import { LinearGradient } from 'expo-linear-gradient';
import QRCode from 'react-native-qrcode-svg';
import { BuildRecord, formatBytes } from '../types/tug777';
import { TugBanner } from './TugBrandMarks';
import { getApiBaseUrl, resolveApiUrl, tugFetch } from '../utils/api';

interface DistributionViewProps {
  builds: BuildRecord[];
  selectedBuildId: string | null;
  onSelectBuild: (id: string) => void;
}

export function DeliveryCard({
  build,
  isPublicShare = false,
}: {
  build: BuildRecord;
  isPublicShare?: boolean;
}) {
  const [fullDownloadUrl, setFullDownloadUrl] = useState<string>('');
  const [fullShareUrl, setFullShareUrl] = useState<string>('');
  const [qrAllowed, setQrAllowed] = useState(false);
  const [copied, setCopied] = useState(false);

  const isDirectApk =
    build.target === 'apk' && Boolean(build.artifactName?.endsWith('.apk'));
  const isPlayBundle = build.target === 'aab';

  useEffect(() => {
    let cancelled = false;
    setQrAllowed(false);
    if (!build.downloadUrl) return;

    const base = getApiBaseUrl();
    const fallbackDownload = base
      ? resolveApiUrl(build.downloadUrl)
      : build.downloadUrl;
    const fallbackShare = base
      ? `${base}/descarga/${build.id}`
      : `/descarga/${build.id}`;
    setFullDownloadUrl(fallbackDownload);
    setFullShareUrl(fallbackShare);

    const endpoint = isPublicShare
      ? `/api/public/builds/${encodeURIComponent(build.id)}/qr`
      : `/api/builds/${encodeURIComponent(build.id)}/qr`;

    const call = isPublicShare
      ? fetch(resolveApiUrl(endpoint))
      : tugFetch(endpoint);
    call
      .then((r) => r.json())
      .then(
        (data: {
          ok?: boolean;
          qrAllowed?: boolean;
          downloadUrl?: string;
          shareUrl?: string;
        }) => {
          if (!cancelled && data.ok) {
            setQrAllowed(Boolean(data.qrAllowed));
            if (data.downloadUrl) setFullDownloadUrl(data.downloadUrl);
            if (data.shareUrl) setFullShareUrl(data.shareUrl);
          }
        },
      )
      .catch(() => {});

    return () => {
      cancelled = true;
    };
  }, [build.id, build.downloadUrl, isPublicShare]);

  const handleCopyLink = async () => {
    const base = getApiBaseUrl();
    const link =
      fullShareUrl || (base ? `${base}/descarga/${build.id}` : `/descarga/${build.id}`);
    try {
      await Clipboard.setStringAsync(link);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      // Ignore clipboard failures
    }
  };

  const handleOpenDownload = () => {
    if (!build.downloadUrl) return;
    const url = fullDownloadUrl || resolveApiUrl(build.downloadUrl);
    void Linking.openURL(url);
  };

  const handleOpenSharePage = () => {
    const base = getApiBaseUrl();
    const link = fullShareUrl || (base ? `${base}/descarga/${build.id}` : '');
    if (link) {
      void Linking.openURL(link);
    }
  };

  return (
    <View style={styles.deliveryCard}>
      <TugBanner height={170} style={styles.cardBanner} />

      <View style={styles.cardBody}>
        <Text style={styles.metaLine}>
          <Text style={styles.targetTag}>{build.target.toUpperCase()}</Text>
          {' · '}v{build.version}
          {build.versionCode ? ` (code ${build.versionCode})` : ''}
          {' · '}
          {formatBytes(build.fileSizeBytes)}
        </Text>

        <Text style={styles.projectTitle}>{build.projectName}</Text>
        <Text style={styles.packageId}>{build.packageId}</Text>

        <View style={styles.sigBox}>
          <Ionicons
            name={build.signed ? 'shield-checkmark' : 'alert-circle'}
            size={18}
            color={build.signed ? '#34d399' : '#fcd34d'}
          />
          <View style={{ flex: 1 }}>
            <Text style={styles.sigTitle}>{build.signatureLabel}</Text>
            {build.sha256 ? (
              <Text style={styles.shaText} numberOfLines={1}>
                SHA-256: {build.sha256}
              </Text>
            ) : null}
          </View>
        </View>

        {isPlayBundle ? (
          <View style={styles.aabNotice}>
            <Ionicons name="cube-outline" size={17} color="#d4af37" />
            <Text style={styles.aabNoticeText}>
              Los archivos .AAB están optimizados para publicación en Google Play
              Console y no se instalan directamente mediante QR en Android.
            </Text>
          </View>
        ) : null}

        <View style={styles.actionsWrap}>
          {build.downloadUrl ? (
            <TouchableOpacity
              activeOpacity={0.85}
              onPress={handleOpenDownload}
              style={styles.goldBtnWrap}
            >
              <LinearGradient
                colors={['#f3d97d', '#d4af37', '#9d741c']}
                style={styles.goldBtn}
              >
                <Ionicons name="download-outline" size={16} color="#050505" />
                <Text style={styles.goldBtnText}>
                  {isPlayBundle
                    ? 'Paquete para Google Play Console'
                    : `Descargar ${build.artifactName || 'Artefacto'}`}
                </Text>
              </LinearGradient>
            </TouchableOpacity>
          ) : null}

          <View style={styles.secondaryActions}>
            <TouchableOpacity
              onPress={() => void handleCopyLink()}
              style={styles.outlineGoldBtn}
            >
              <Ionicons
                name={copied ? 'checkmark' : 'copy-outline'}
                size={14}
                color={copied ? '#34d399' : '#d4af37'}
              />
              <Text style={styles.outlineGoldText}>
                {copied ? 'Enlace copiado' : 'Copiar enlace público'}
              </Text>
            </TouchableOpacity>

            {!isPublicShare ? (
              <TouchableOpacity
                onPress={handleOpenSharePage}
                style={styles.linkBtn}
              >
                <Ionicons name="share-social-outline" size={14} color="#d4d4d4" />
                <Text style={styles.linkBtnText}>Abrir página de entrega</Text>
              </TouchableOpacity>
            ) : null}
          </View>
        </View>

        {isDirectApk ? (
          <View style={styles.qrCard}>
            {qrAllowed && fullDownloadUrl ? (
              <View style={styles.qrBox}>
                <QRCode
                  value={fullDownloadUrl}
                  size={170}
                  color="#d4af37"
                  backgroundColor="#050505"
                />
              </View>
            ) : (
              <View style={styles.qrPlaceholder}>
                <Ionicons name="qr-code-outline" size={32} color="#d4af37" />
                <Text style={styles.mutedText}>Generando QR...</Text>
              </View>
            )}
            <Text style={styles.qrCaption}>
              Escanea para instalar .APK en móvil
            </Text>
          </View>
        ) : null}
      </View>
    </View>
  );
}

export function DistributionView({
  builds,
  selectedBuildId,
  onSelectBuild,
}: DistributionViewProps) {
  const deliverableBuilds = builds.filter((b) => Boolean(b.downloadUrl));
  const activeBuild =
    deliverableBuilds.find((b) => b.id === selectedBuildId) ||
    deliverableBuilds[0] ||
    null;

  return (
    <View style={styles.container}>
      {deliverableBuilds.length > 0 ? (
        <View style={{ gap: 8 }}>
          <Text style={styles.mutedText}>Entregas disponibles:</Text>
          <ScrollView
            horizontal
            showsHorizontalScrollIndicator={false}
            contentContainerStyle={{ gap: 8 }}
          >
            {deliverableBuilds.map((b) => {
              const active = activeBuild?.id === b.id;
              return (
                <TouchableOpacity
                  key={b.id}
                  onPress={() => onSelectBuild(b.id)}
                  style={[styles.chip, active && styles.chipActive]}
                >
                  <Text
                    style={[styles.chipText, active && styles.chipTextActive]}
                  >
                    {b.projectName} · {b.target.toUpperCase()} v{b.version}
                  </Text>
                </TouchableOpacity>
              );
            })}
          </ScrollView>
        </View>
      ) : null}

      {activeBuild ? (
        <DeliveryCard build={activeBuild} />
      ) : (
        <View style={styles.emptyCard}>
          <Text style={styles.emptyTitle}>
            No hay artefactos compilados todavía.
          </Text>
          <Text style={styles.emptySub}>
            Compila cualquier proyecto en Web, .APK o .AAB para publicar su
            tarjeta de entrega aquí.
          </Text>
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    gap: 16,
  },
  chip: {
    borderRadius: 8,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#000000',
    paddingHorizontal: 12,
    paddingVertical: 8,
  },
  chipActive: {
    borderColor: '#d4af37',
    backgroundColor: '#d4af37',
  },
  chipText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#d4d4d4',
  },
  chipTextActive: {
    color: '#000000',
    fontWeight: '700',
  },
  deliveryCard: {
    borderRadius: 14,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.45)',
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
    padding: 18,
    gap: 12,
  },
  metaLine: {
    fontSize: 12,
    color: '#a3a3a3',
  },
  targetTag: {
    color: '#d4af37',
    fontWeight: '700',
  },
  projectTitle: {
    fontSize: 22,
    fontWeight: '700',
    color: '#ffffff',
  },
  packageId: {
    fontSize: 12,
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    color: '#a3a3a3',
  },
  sigBox: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#000000',
    padding: 12,
  },
  sigTitle: {
    fontSize: 12,
    fontWeight: '600',
    color: '#e5e5e5',
  },
  shaText: {
    marginTop: 4,
    fontSize: 11,
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    color: '#737373',
  },
  aabNotice: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.3)',
    backgroundColor: '#000000',
    padding: 12,
  },
  aabNoticeText: {
    flex: 1,
    fontSize: 12,
    lineHeight: 17,
    color: '#d4d4d4',
  },
  actionsWrap: {
    gap: 10,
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
  secondaryActions: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    alignItems: 'center',
    gap: 12,
  },
  outlineGoldBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.45)',
    backgroundColor: '#000000',
    paddingHorizontal: 14,
    paddingVertical: 10,
  },
  outlineGoldText: {
    fontSize: 12,
    fontWeight: '700',
    color: '#d4af37',
  },
  linkBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingVertical: 8,
  },
  linkBtnText: {
    fontSize: 12,
    color: '#d4d4d4',
  },
  qrCard: {
    alignItems: 'center',
    borderRadius: 12,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.3)',
    backgroundColor: '#000000',
    padding: 16,
  },
  qrBox: {
    padding: 8,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.35)',
    backgroundColor: '#050505',
  },
  qrPlaceholder: {
    width: 170,
    height: 170,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
  },
  qrCaption: {
    marginTop: 10,
    fontSize: 12,
    fontWeight: '600',
    color: '#d4af37',
  },
  mutedText: {
    fontSize: 12,
    color: '#a3a3a3',
  },
  emptyCard: {
    borderRadius: 14,
    borderWidth: 1,
    borderStyle: 'dashed',
    borderColor: '#262626',
    backgroundColor: '#070707',
    padding: 32,
    alignItems: 'center',
  },
  emptyTitle: {
    fontSize: 14,
    fontWeight: '600',
    color: '#d4d4d4',
    textAlign: 'center',
  },
  emptySub: {
    marginTop: 6,
    fontSize: 12,
    color: '#737373',
    textAlign: 'center',
  },
});
