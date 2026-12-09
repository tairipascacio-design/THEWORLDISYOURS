import { useEffect, useMemo, useRef } from 'react';
import { Animated, Dimensions, StyleSheet, View, ViewStyle } from 'react-native';

interface GoldParticlesCanvasProps {
  density?: number;
  style?: ViewStyle;
}

interface ParticleConfig {
  id: number;
  xPct: number;
  yStartPct: number;
  size: number;
  duration: number;
  delay: number;
  glow: boolean;
}

export function GoldParticlesCanvas({
  density = 24,
  style,
}: GoldParticlesCanvasProps) {
  const { height } = Dimensions.get('window');

  const particles = useMemo<ParticleConfig[]>(
    () =>
      Array.from({ length: Math.min(density, 36) }, (_, idx) => ({
        id: idx,
        xPct: ((idx * 37 + 13) % 96) + 2,
        yStartPct: ((idx * 53 + 7) % 92) + 4,
        size: 1.5 + (idx % 3) * 0.9,
        duration: 3200 + (idx % 5) * 900,
        delay: (idx % 6) * 450,
        glow: idx % 3 === 0,
      })),
    [density],
  );

  return (
    <View pointerEvents="none" style={[StyleSheet.absoluteFill, style]}>
      {particles.map((p) => (
        <ParticleDot key={p.id} config={p} containerHeight={height} />
      ))}
    </View>
  );
}

function ParticleDot({
  config,
  containerHeight,
}: {
  config: ParticleConfig;
  containerHeight: number;
}) {
  const anim = useRef(new Animated.Value(0)).current;

  useEffect(() => {
    const loop = Animated.loop(
      Animated.sequence([
        Animated.delay(config.delay),
        Animated.timing(anim, {
          toValue: 1,
          duration: config.duration,
          useNativeDriver: true,
        }),
      ]),
    );
    loop.start();
    return () => loop.stop();
  }, [anim, config.delay, config.duration]);

  const translateY = anim.interpolate({
    inputRange: [0, 1],
    outputRange: [0, -Math.max(80, containerHeight * 0.14)],
  });

  const opacity = anim.interpolate({
    inputRange: [0, 0.25, 0.75, 1],
    outputRange: [0.15, 0.85, 0.6, 0.1],
  });

  return (
    <Animated.View
      style={{
        position: 'absolute',
        left: `${config.xPct}%`,
        top: `${config.yStartPct}%`,
        width: config.size,
        height: config.size,
        borderRadius: config.size,
        backgroundColor: config.glow ? '#fff3b0' : '#d4af37',
        opacity,
        transform: [{ translateY }],
      }}
    />
  );
}
