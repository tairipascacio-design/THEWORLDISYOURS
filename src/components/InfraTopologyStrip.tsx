import {
  ActivityIndicator,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { TopologyStatus } from '../types/tug777';

interface InfraTopologyStripProps {
  topology: TopologyStatus | null;
  loading: boolean;
  onRefresh: () => void;
}

export function InfraTopologyStrip({
  topology,
  loading,
  onRefresh,
}: InfraTopologyStripProps) {
  const nodes = [
    {
      key: 'ubuntu',
      label: 'Servidor Ubuntu',
      value: topology
        ? `${topology.ubuntuHost.mode.toUpperCase()} · ${
            topology.ubuntuHost.status === 'online'
              ? 'Activo'
              : topology.ubuntuHost.status === 'degraded'
                ? 'Parcial'
                : 'Sin conexión'
          }`
        : 'Sondeando...',
      ok: topology?.ubuntuHost.status === 'online',
      warn: topology?.ubuntuHost.status === 'degraded',
      icon: 'server-outline' as const,
    },
    {
      key: 'pb',
      label: 'PocketBase',
      value: topology
        ? `${topology.pocketbase.status === 'online' ? 'Conectado' : 'Local / Inactivo'} · :${topology.pocketbase.port}`
        : 'Sondeando...',
      ok: topology?.pocketbase.status === 'online',
      warn: topology?.pocketbase.status === 'offline',
      icon: 'layers-outline' as const,
    },
    {
      key: 'ai',
      label: 'Router IA (/v1/ai)',
      value: topology
        ? topology.aiRouter.status === 'online'
          ? 'Operativo'
          : topology.aiRouter.status === 'degraded'
            ? 'Parcial'
            : 'Sin configurar'
        : 'Sondeando...',
      ok: topology?.aiRouter.status === 'online',
      warn: topology?.aiRouter.status === 'degraded',
      icon: 'hardware-chip-outline' as const,
    },
    {
      key: 'android',
      label: 'Motor Android',
      value: topology
        ? topology.androidEngine.status === 'ready'
          ? 'JDK + Gradle listos'
          : 'Solo Web / Bundle'
        : 'Sondeando...',
      ok: topology?.androidEngine.status === 'ready',
      warn: topology?.androidEngine.status !== 'ready',
      icon: 'phone-portrait-outline' as const,
    },
    {
      key: 'keystore',
      label: `Keystore (${topology?.keystore.alias || 'tug777'})`,
      value: topology
        ? topology.keystore.status === 'verified'
          ? 'Firmado listo'
          : 'Pendiente'
        : 'Sondeando...',
      ok: topology?.keystore.status === 'verified',
      warn: topology?.keystore.status !== 'verified',
      icon: 'key-outline' as const,
    },
  ];

  return (
    <View style={styles.strip}>
      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        contentContainerStyle={styles.nodesRow}
      >
        {nodes.map((node) => {
          const statusColor = node.ok
            ? '#34d399'
            : node.warn
              ? '#fcd34d'
              : '#fb7185';
          return (
            <View key={node.key} style={styles.nodeCard}>
              <Ionicons name={node.icon} size={16} color={statusColor} />
              <View style={styles.nodeTextWrap}>
                <Text style={styles.nodeLabel} numberOfLines={1}>
                  {node.label}
                </Text>
                <Text
                  style={[styles.nodeValue, { color: statusColor }]}
                  numberOfLines={1}
                >
                  {node.value}
                </Text>
              </View>
            </View>
          );
        })}

        <TouchableOpacity
          activeOpacity={0.8}
          onPress={onRefresh}
          disabled={loading}
          style={[styles.refreshBtn, loading && styles.disabled]}
        >
          {loading ? (
            <ActivityIndicator size="small" color="#d4af37" />
          ) : (
            <Ionicons name="refresh" size={14} color="#d4af37" />
          )}
          <Text style={styles.refreshText}>Sondear Infra</Text>
        </TouchableOpacity>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  strip: {
    borderBottomWidth: 1,
    borderBottomColor: 'rgba(212,175,55,0.2)',
    backgroundColor: 'rgba(5,5,5,0.96)',
    paddingVertical: 10,
  },
  nodesRow: {
    paddingHorizontal: 16,
    gap: 8,
    alignItems: 'center',
  },
  nodeCard: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: '#262626',
    backgroundColor: 'rgba(0,0,0,0.8)',
    paddingHorizontal: 12,
    paddingVertical: 8,
    minWidth: 165,
  },
  nodeTextWrap: {
    flex: 1,
  },
  nodeLabel: {
    fontSize: 11,
    color: '#a3a3a3',
  },
  nodeValue: {
    fontSize: 12,
    fontWeight: '700',
    marginTop: 1,
  },
  refreshBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.35)',
    backgroundColor: '#0a0a0a',
    paddingHorizontal: 14,
    paddingVertical: 10,
  },
  refreshText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#d4af37',
  },
  disabled: {
    opacity: 0.5,
  },
});
