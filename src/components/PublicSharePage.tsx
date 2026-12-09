import { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { BuildRecord } from '../types/tug777';
import { GoldParticlesCanvas } from './GoldParticlesCanvas';
import { DeliveryCard } from './DistributionView';
import { TugGlobalWatermarks } from './TugBrandMarks';
import { resolveApiUrl } from '../utils/api';

interface PublicSharePageProps {
  buildId: string;
  onBackToPanel: () => void;
}

export function PublicSharePage({
  buildId,
  onBackToPanel,
}: PublicSharePageProps) {
  const [build, setBuild] = useState<BuildRecord | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    fetch(resolveApiUrl(`/api/public/builds/${encodeURIComponent(buildId)}`))
      .then((r) => r.json())
      .then((data: { ok?: boolean; build?: BuildRecord; error?: string }) => {
        if (cancelled) return;
        if (data.ok && data.build) {
          setBuild(data.build);
        } else {
          setError(data.error || 'Artefacto no encontrado.');
        }
      })
      .catch((err) => {
        if (!cancelled) setError((err as Error).message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [buildId]);

  return (
    <View style={styles.root}>
      <GoldParticlesCanvas density={22} />

      <View style={styles.header}>
        <View>
          <Text style={styles.brandTitle}>TUG777</Text>
          <Text style={styles.brandSubtitle}>
            PLATFORM APPS • DESCARGA DIRECTA
          </Text>
        </View>
        <TouchableOpacity onPress={onBackToPanel} style={styles.backBtn}>
          <Ionicons name="arrow-back" size={14} color="#d4af37" />
          <Text style={styles.backText}>Ir al Panel TUG777</Text>
        </TouchableOpacity>
      </View>

      <ScrollView contentContainerStyle={styles.scrollBody}>
        {loading ? (
          <View style={styles.statusCard}>
            <ActivityIndicator size="small" color="#d4af37" />
            <Text style={styles.loadingText}>
              Cargando entrega oficial TUG777...
            </Text>
          </View>
        ) : error || !build ? (
          <View style={styles.errorCard}>
            <Text style={styles.errorText}>
              {error || 'No se encontró la entrega solicitada.'}
            </Text>
          </View>
        ) : (
          <DeliveryCard build={build} isPublicShare />
        )}
      </ScrollView>

      <TugGlobalWatermarks />
    </View>
  );
}

const styles = StyleSheet.create({
  root: {
    flex: 1,
    backgroundColor: '#000000',
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    borderBottomWidth: 1,
    borderBottomColor: 'rgba(212,175,55,0.3)',
    backgroundColor: 'rgba(0,0,0,0.92)',
    paddingHorizontal: 16,
    paddingVertical: 14,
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
  backBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  backText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#d4af37',
  },
  scrollBody: {
    padding: 16,
    paddingBottom: 60,
  },
  statusCard: {
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: '#070707',
    padding: 32,
    alignItems: 'center',
    gap: 10,
  },
  loadingText: {
    fontSize: 13,
    color: '#a3a3a3',
  },
  errorCard: {
    borderRadius: 14,
    borderWidth: 1,
    borderColor: 'rgba(244,63,94,0.4)',
    backgroundColor: '#070707',
    padding: 24,
    alignItems: 'center',
  },
  errorText: {
    fontSize: 13,
    color: '#fecdd3',
  },
});
