import { useEffect, useState } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';
import { GoldParticlesCanvas } from './GoldParticlesCanvas';
import { TugBanner } from './TugBrandMarks';

interface SplashScreenProps {
  onComplete: () => void;
}

export function SplashScreen({ onComplete }: SplashScreenProps) {
  const [progress, setProgress] = useState(14);

  useEffect(() => {
    const start = Date.now();
    const duration = 1250;
    const timer = setInterval(() => {
      const elapsed = Date.now() - start;
      const pct = Math.min(100, Math.round((elapsed / duration) * 100));
      setProgress(pct);
      if (pct >= 100) {
        clearInterval(timer);
        setTimeout(onComplete, 160);
      }
    }, 32);
    return () => clearInterval(timer);
  }, [onComplete]);

  return (
    <View style={styles.root}>
      <GoldParticlesCanvas density={34} />

      <View style={styles.content}>
        <View style={styles.bannerWrap}>
          <TugBanner height={190} />
        </View>

        <Text style={styles.brandTitle}>TUG777</Text>
        <Text style={styles.brandSubtitle}>PLATFORM APPS</Text>

        <View style={styles.progressSection}>
          <View style={styles.progressTrack}>
            <LinearGradient
              colors={['#8a6618', '#d4af37', '#fff3b0']}
              start={{ x: 0, y: 0 }}
              end={{ x: 1, y: 0 }}
              style={[styles.progressFill, { width: `${progress}%` }]}
            />
          </View>
          <View style={styles.progressLabels}>
            <Text style={styles.progressStatus}>
              Inicializando workspace y topología
            </Text>
            <Text style={styles.progressPct}>{progress}%</Text>
          </View>
        </View>

        <TouchableOpacity
          activeOpacity={0.85}
          onPress={onComplete}
          style={styles.enterBtn}
        >
          <Text style={styles.enterBtnText}>Entrar al panel</Text>
        </TouchableOpacity>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  root: {
    ...StyleSheet.absoluteFillObject,
    zIndex: 50,
    backgroundColor: '#000000',
    justifyContent: 'center',
    alignItems: 'center',
    paddingHorizontal: 24,
  },
  content: {
    width: '100%',
    maxWidth: 440,
    alignItems: 'center',
  },
  bannerWrap: {
    width: '100%',
    marginBottom: 24,
    borderRadius: 14,
    overflow: 'hidden',
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.4)',
  },
  brandTitle: {
    fontSize: 44,
    fontWeight: '900',
    fontStyle: 'italic',
    letterSpacing: 5,
    color: '#d4af37',
  },
  brandSubtitle: {
    marginTop: 6,
    fontSize: 11,
    fontWeight: '600',
    letterSpacing: 4,
    color: 'rgba(212,175,55,0.8)',
  },
  progressSection: {
    width: '100%',
    maxWidth: 340,
    marginTop: 28,
  },
  progressTrack: {
    height: 7,
    width: '100%',
    borderRadius: 99,
    backgroundColor: '#171717',
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.25)',
    overflow: 'hidden',
  },
  progressFill: {
    height: '100%',
    borderRadius: 99,
  },
  progressLabels: {
    marginTop: 10,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  progressStatus: {
    fontSize: 11,
    color: '#a3a3a3',
  },
  progressPct: {
    fontSize: 11,
    fontWeight: '700',
    color: '#d4af37',
  },
  enterBtn: {
    marginTop: 24,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: 'rgba(212,175,55,0.35)',
    backgroundColor: 'rgba(10,10,10,0.9)',
    paddingHorizontal: 18,
    paddingVertical: 10,
  },
  enterBtnText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#d4af37',
  },
});
