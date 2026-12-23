import { Box, Paper, Typography } from '@mui/material';
import { alpha } from '@mui/material/styles';
import { motion, useReducedMotion } from 'motion/react';

export default function StatCard({
  label,
  value,
  helper,
  icon,
  tone = 'primary',
  index = 0,
}) {
  const prefersReducedMotion = useReducedMotion();
  const cappedIndex = Math.min(Math.max(Number(index) || 0, 0), 7);

  return (
    <motion.div
      style={{ height: '100%' }}
      initial={prefersReducedMotion ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={
        prefersReducedMotion
          ? { duration: 0 }
          : { duration: 0.2, delay: cappedIndex * 0.04, ease: [0.22, 1, 0.36, 1] }
      }
    >
      <Paper
        sx={{
          p: 2.5,
          height: '100%',
          transition: 'transform 180ms ease, box-shadow 180ms ease',
          '&:hover': {
            transform: 'translateY(-2px)',
            boxShadow: 3,
          },
          '@media (prefers-reduced-motion: reduce)': {
            transition: 'none',
            '&:hover': {
              transform: 'none',
            },
          },
        }}
      >
      <Box
        sx={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'flex-start',
          gap: 1.5,
          minWidth: 0,
        }}
      >
        <Box sx={{ minWidth: 0, flexGrow: 1 }}>
          <Typography
            variant="body2"
            color="text.secondary"
            fontWeight={500}
            noWrap
          >
            {label}
          </Typography>
          <Typography
            variant="h4"
            sx={{
              mt: 0.75,
              fontVariantNumeric: 'tabular-nums',
              lineHeight: 1.15,
            }}
          >
            {value ?? 0}
          </Typography>
          {helper && (
            <Typography
              variant="caption"
              color="text.secondary"
              sx={{ mt: 0.75, display: 'block', overflowWrap: 'anywhere' }}
            >
              {helper}
            </Typography>
          )}
        </Box>
        {icon && (
          <Box
            sx={(theme) => {
              const paletteTone = theme.palette[tone] || theme.palette.primary;
              const iconColor =
                tone === 'warning' ? theme.palette.warning.dark : paletteTone.main;
              return {
                width: 40,
                height: 40,
                borderRadius: 1.5,
                bgcolor: alpha(paletteTone.main, tone === 'warning' ? 0.18 : 0.1),
                color: iconColor,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
              };
            }}
          >
            {icon}
          </Box>
        )}
      </Box>
      </Paper>
    </motion.div>
  );
}
