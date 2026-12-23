import { useEffect, useState } from 'react';
import { Box, Typography } from '@mui/material';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';

export default function WelcomeLampIntro() {
  const shouldReduceMotion = useReducedMotion();
  const [visible, setVisible] = useState(() => !shouldReduceMotion);

  useEffect(() => {
    if (shouldReduceMotion) {
      setVisible(false);
      return undefined;
    }

    const dismiss = () => setVisible(false);
    const timer = setTimeout(dismiss, 1850);

    window.addEventListener('keydown', dismiss, { once: true });
    return () => {
      clearTimeout(timer);
      window.removeEventListener('keydown', dismiss);
    };
  }, [shouldReduceMotion]);

  return (
    <AnimatePresence>
      {visible && (
        <Box
          component={motion.div}
          onClick={() => setVisible(false)}
          role="dialog"
          aria-label="Welcome to Resolve360"
          initial={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.32, ease: 'easeOut' }}
          sx={{
            position: 'fixed',
            inset: 0,
            zIndex: 2000,
            bgcolor: '#030B07',
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            justifyContent: 'center',
            overflow: 'hidden',
            cursor: 'pointer',
            userSelect: 'none',
          }}
        >
          {/* Lamp Spotlight Stage */}
          <Box
            sx={{
              position: 'relative',
              width: '100%',
              height: 420,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              isolation: 'isolate',
            }}
          >
            {/* Left conic emerald beam */}
            <Box
              component={motion.div}
              initial={{ opacity: 0.35, width: '13rem' }}
              animate={{ opacity: 1, width: '28rem' }}
              transition={{ delay: 0.08, duration: 0.72, ease: 'easeInOut' }}
              sx={{
                position: 'absolute',
                top: 48,
                right: '50%',
                height: 240,
                maxWidth: '48vw',
                background:
                  'conic-gradient(from 70deg at center top, #22C55E, transparent 42%, transparent)',
                WebkitMaskImage:
                  'radial-gradient(closest-side, white, transparent)',
                maskImage: 'radial-gradient(closest-side, white, transparent)',
                pointerEvents: 'none',
              }}
            />

            {/* Right conic emerald beam */}
            <Box
              component={motion.div}
              initial={{ opacity: 0.35, width: '13rem' }}
              animate={{ opacity: 1, width: '28rem' }}
              transition={{ delay: 0.08, duration: 0.72, ease: 'easeInOut' }}
              sx={{
                position: 'absolute',
                top: 48,
                left: '50%',
                height: 240,
                maxWidth: '48vw',
                background:
                  'conic-gradient(from 290deg at center top, transparent, transparent 58%, #22C55E)',
                WebkitMaskImage:
                  'radial-gradient(closest-side, white, transparent)',
                maskImage: 'radial-gradient(closest-side, white, transparent)',
                pointerEvents: 'none',
              }}
            />

            {/* Soft emerald central glow */}
            <Box
              component={motion.div}
              initial={{ opacity: 0.3, scale: 0.8 }}
              animate={{ opacity: 0.75, scale: 1 }}
              transition={{ delay: 0.08, duration: 0.72, ease: 'easeInOut' }}
              sx={{
                position: 'absolute',
                top: 26,
                width: { xs: 240, sm: 420 },
                height: 150,
                borderRadius: '50%',
                bgcolor: 'rgba(34, 197, 94, 0.42)',
                filter: 'blur(56px)',
                pointerEvents: 'none',
              }}
            />

            {/* Focused upper light core */}
            <Box
              component={motion.div}
              initial={{ width: '8rem', opacity: 0.4 }}
              animate={{ width: '18rem', opacity: 0.9 }}
              transition={{ delay: 0.08, duration: 0.72, ease: 'easeInOut' }}
              sx={{
                position: 'absolute',
                top: 44,
                height: 92,
                borderRadius: '50%',
                bgcolor: 'rgba(74, 222, 128, 0.55)',
                filter: 'blur(34px)',
                pointerEvents: 'none',
              }}
            />

            {/* Glowing horizontal emerald lamp tube line */}
            <Box
              component={motion.div}
              initial={{ width: '12rem', opacity: 0.5 }}
              animate={{ width: '28rem', opacity: 1 }}
              transition={{ delay: 0.08, duration: 0.72, ease: 'easeInOut' }}
              sx={{
                position: 'absolute',
                top: 48,
                height: '2.5px',
                maxWidth: '84vw',
                borderRadius: 999,
                bgcolor: '#6EE7B7',
                boxShadow: '0 0 22px 2px rgba(74, 222, 128, 0.8)',
                pointerEvents: 'none',
              }}
            />

            {/* Dark ceiling mask above the lamp bar */}
            <Box
              sx={{
                position: 'absolute',
                top: 0,
                left: 0,
                right: 0,
                height: 48,
                bgcolor: '#030B07',
                pointerEvents: 'none',
              }}
            />

            {/* Headline illuminated inside the emerald beam */}
            <Box
              component={motion.div}
              initial={{ opacity: 0.25, y: 44 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: 0.14, duration: 0.68, ease: [0.22, 1, 0.36, 1] }}
              sx={{
                position: 'relative',
                zIndex: 2,
                mt: 4,
                px: 3,
                textAlign: 'center',
              }}
            >
              <Typography
                variant="h1"
                sx={{
                  fontSize: { xs: '2.25rem', sm: '3.5rem', md: '4.25rem' },
                  fontWeight: 600,
                  lineHeight: 1.08,
                  letterSpacing: '-0.025em',
                  background:
                    'linear-gradient(180deg, #ECFDF5 0%, #B6CBC0 55%, #7F978B 100%)',
                  WebkitBackgroundClip: 'text',
                  WebkitTextFillColor: 'transparent',
                  backgroundClip: 'text',
                }}
              >
                Welcome to
                <br />
                Resolve360
              </Typography>
            </Box>
          </Box>
        </Box>
      )}
    </AnimatePresence>
  );
}
