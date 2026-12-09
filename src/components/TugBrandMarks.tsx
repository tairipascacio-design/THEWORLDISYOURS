import { useState } from 'react';
import { Image, StyleSheet, Text, View, ViewStyle } from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';

interface TugBannerProps {
  height?: number;
  style?: ViewStyle;
}

const BANNER_SOURCE = require('../../public/tug777-banner.jpg');

export function TugBanner({ height = 176, style }: TugBannerProps) {
  const [imgFailed, setImgFailed] = useState(false);

  return (
    <View style={[styles.bannerContainer, { height }, style]}>
      {!imgFailed ? (
        <Image
          source={BANNER_SOURCE}
          resizeMode="cover"
          onError={() => setImgFailed(true)}
          style={StyleSheet.absoluteFillObject}
          accessibilityLabel="TUG777"
        />
      ) : (
        <LinearGradient
          colors={['rgba(212,175,55,0.22)', '#050505']}
          style={[StyleSheet.absoluteFillObject, styles.fallbackCenter]}
        >
          <Text style={styles.fallbackTitle}>tug777</Text>
          <Text style={styles.fallbackSub}>PLATFORM APPS</Text>
        </LinearGradient>
      )}
      <LinearGradient
        colors={['rgba(0,0,0,0.20)', 'transparent', 'rgba(0,0,0,0.68)']}
        style={StyleSheet.absoluteFillObject}
      />
    </View>
  );
}

/**
 * Marca de agua fija en texto plano "tug777" (sin cuadros ni números separados).
 */
export function TugGlobalWatermarks() {
  return (
    <View pointerEvents="none" style={styles.watermarkLayer}>
      <Text style={styles.fixedCornerWatermark}>tug777</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  bannerContainer: {
    width: '100%',
    overflow: 'hidden',
    backgroundColor: '#050505',
    borderWidth: 1,
    borderColor: 'rgba(212, 175, 55, 0.30)',
    borderRadius: 12,
  },
  fallbackCenter: {
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 20,
  },
  fallbackTitle: {
    fontSize: 38,
    fontWeight: '900',
    fontStyle: 'italic',
    letterSpacing: 5,
    color: '#d4af37',
  },
  fallbackSub: {
    marginTop: 6,
    fontSize: 11,
    letterSpacing: 3.5,
    color: 'rgba(212, 175, 55, 0.8)',
  },
  watermarkLayer: {
    ...StyleSheet.absoluteFillObject,
    zIndex: 40,
    justifyContent: 'flex-end',
    alignItems: 'flex-end',
    paddingRight: 18,
    paddingBottom: 20,
  },
  fixedCornerWatermark: {
    fontSize: 15,
    fontWeight: '900',
    fontStyle: 'italic',
    letterSpacing: 2.2,
    color: 'rgba(229, 193, 88, 0.42)',
    textShadowColor: 'rgba(0, 0, 0, 0.75)',
    textShadowOffset: { width: 0, height: 1 },
    textShadowRadius: 3,
  },
});
