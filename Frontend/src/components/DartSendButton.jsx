import { Box, Button, Typography } from '@mui/material';
import { alpha } from '@mui/material/styles';
import { Check } from '@mui/icons-material';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';

function OrigamiDartSvg() {
  return (
    <svg
      width="42"
      height="32"
      viewBox="0 0 42 32"
      fill="none"
      aria-hidden="true"
      style={{ display: 'block' }}
    >
      {/* Top bright wing facet */}
      <polygon points="3,14 40,2 21,21" fill="#F3F9F5" />
      {/* Center folded keel */}
      <polygon points="21,21 40,2 28,28" fill="#CBE7D5" />
      {/* Underside shadow wing */}
      <polygon points="21,21 28,28 18,26" fill="#7AB893" />
      <polygon points="3,14 21,21 18,26" fill="#DFEFE5" />
    </svg>
  );
}

/**
 * Three-stage animated submit button inspired by a folded origami dart launch:
 * - 'idle' | 'sending': crisp emerald pill button
 * - 'flying': button collapses while the origami dart launches upward-right with twin speed trails
 * - 'sent': crisp checkmark + sent confirmation label
 */
export default function DartSendButton({
  phase = 'idle',
  label = 'Fold & send',
  sendingLabel = 'Sending...',
  sentLabel = 'Sent',
  disabled = false,
  type = 'submit',
}) {
  const shouldReduceMotion = useReducedMotion();
  const isSending = phase === 'sending';
  const isFlying = phase === 'flying';
  const isSent = phase === 'sent';

  return (
    <Box
      sx={{
        position: 'relative',
        display: 'inline-flex',
        alignItems: 'center',
        justifyContent: 'center',
        minWidth: 152,
        height: 44,
        overflow: 'visible',
      }}
    >
      <AnimatePresence mode="wait" initial={false}>
        {(phase === 'idle' || isSending) && (
          <motion.div
            key="dart-btn"
            initial={shouldReduceMotion ? false : { opacity: 0, scale: 0.92 }}
            animate={{ opacity: 1, scale: 1 }}
            exit={
              shouldReduceMotion
                ? { opacity: 0 }
                : { opacity: 0, scale: 0.65, transition: { duration: 0.14 } }
            }
            style={{ width: '100%' }}
          >
            <Button
              type={type}
              variant="contained"
              fullWidth
              disabled={disabled || isSending}
              sx={(theme) => ({
                height: 44,
                px: 3,
                borderRadius: 999,
                bgcolor: theme.palette.primary.main,
                color: theme.palette.common.white,
                fontWeight: 600,
                fontSize: '0.925rem',
                boxShadow: `0 6px 18px ${alpha(theme.palette.primary.main, 0.24)}`,
                transition: 'transform 160ms ease, box-shadow 160ms ease, background-color 160ms ease',
                '&:hover': {
                  bgcolor: theme.palette.primary.dark,
                  transform: 'translateY(-1px)',
                  boxShadow: `0 10px 24px ${alpha(theme.palette.primary.main, 0.32)}`,
                },
                '@media (prefers-reduced-motion: reduce)': {
                  transition: 'none',
                  '&:hover': { transform: 'none' },
                },
              })}
            >
              {isSending ? sendingLabel : label}
            </Button>
          </motion.div>
        )}

        {isFlying && (
          <Box
            key="dart-flying"
            aria-live="polite"
            sx={{
              position: 'relative',
              width: 152,
              height: 44,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              pointerEvents: 'none',
              overflow: 'visible',
            }}
          >
            {/* Twin diagonal speed trails */}
            <Box
              component={motion.svg}
              width="120"
              height="74"
              viewBox="0 0 120 74"
              fill="none"
              aria-hidden="true"
              initial={{ opacity: 0 }}
              animate={{ opacity: [0, 0.9, 0] }}
              transition={{ duration: 0.56, ease: 'easeOut' }}
              sx={{
                position: 'absolute',
                left: 10,
                bottom: -4,
                overflow: 'visible',
              }}
            >
              <motion.line
                x1="12"
                y1="56"
                x2="78"
                y2="24"
                stroke="#4F9D69"
                strokeWidth="2"
                strokeLinecap="round"
                initial={{ pathLength: 0, opacity: 0 }}
                animate={{ pathLength: [0, 1], opacity: [0, 0.85, 0] }}
                transition={{ duration: 0.52, ease: [0.22, 1, 0.36, 1] }}
              />
              <motion.line
                x1="22"
                y1="64"
                x2="82"
                y2="34"
                stroke="#7AB893"
                strokeWidth="1.6"
                strokeLinecap="round"
                initial={{ pathLength: 0, opacity: 0 }}
                animate={{ pathLength: [0, 1], opacity: [0, 0.65, 0] }}
                transition={{ duration: 0.52, delay: 0.04, ease: [0.22, 1, 0.36, 1] }}
              />
            </Box>

            {/* Launching folded origami dart */}
            <Box
              component={motion.div}
              initial={{ x: -8, y: 6, scale: 0.72, rotate: -6, opacity: 0 }}
              animate={{
                x: [-8, 22, 68],
                y: [6, -12, -38],
                scale: [0.72, 1.05, 0.85],
                rotate: [-6, -2, 4],
                opacity: [0, 1, 1, 0],
              }}
              transition={{ duration: 0.56, ease: [0.22, 1, 0.36, 1] }}
              sx={{
                filter: 'drop-shadow(0 8px 14px rgba(31, 122, 76, 0.28))',
              }}
            >
              <OrigamiDartSvg />
            </Box>
          </Box>
        )}

        {isSent && (
          <Box
            key="dart-sent"
            component={motion.div}
            initial={shouldReduceMotion ? false : { opacity: 0, scale: 0.85, y: 4 }}
            animate={{ opacity: 1, scale: 1, y: 0 }}
            transition={{ duration: 0.22, ease: [0.22, 1, 0.36, 1] }}
            sx={(theme) => ({
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: 0.85,
              px: 2.5,
              height: 44,
              borderRadius: 999,
              bgcolor: alpha(theme.palette.primary.main, 0.1),
              border: `1px solid ${alpha(theme.palette.primary.main, 0.28)}`,
              color: theme.palette.primary.dark,
            })}
          >
            <Check sx={{ fontSize: 18, color: 'primary.main' }} />
            <Typography variant="body2" fontWeight={600}>
              {sentLabel}
            </Typography>
          </Box>
        )}
      </AnimatePresence>
    </Box>
  );
}
