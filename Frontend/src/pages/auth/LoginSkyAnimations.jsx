import { Box } from '@mui/material';
import { alpha } from '@mui/material/styles';
import { motion } from 'motion/react';

export function PaperPlaneSvg({ size = 24, color = 'currentColor' }) {
  return (
    <Box
      component="svg"
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      aria-hidden="true"
      sx={{ display: 'block' }}
    >
      <path
        d="M21.5 3.5L2.8 10.6c-.7.27-.68 1.26.03 1.5l5.45 1.84 9.22-7.34-7.18 8.33v4.42c0 .73.9 1.07 1.38.52l2.9-3.33 4.35 1.47c.54.18 1.11-.16 1.21-.72L22.5 4.46c.1-.58-.44-1.08-1-.96z"
        fill={color}
      />
    </Box>
  );
}

function BirdSvg({ size = 14 }) {
  return (
    <Box
      component="svg"
      width={size}
      height={size * 0.6}
      viewBox="0 0 24 14"
      fill="none"
      aria-hidden="true"
      sx={{ display: 'block' }}
    >
      <path
        d="M2 10c3.2-4.2 6.8-4.2 10 0 3.2-4.2 6.8-4.2 10 0"
        stroke="currentColor"
        strokeWidth="1.75"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </Box>
  );
}

function CloudSvg({ width = 160 }) {
  return (
    <Box
      component="svg"
      width={width}
      height={width * 0.38}
      viewBox="0 0 200 76"
      fill="none"
      aria-hidden="true"
      sx={{ display: 'block' }}
    >
      <path
        d="M32 62h136c13.3 0 24-9.8 24-22 0-11.2-9-20.4-20.7-21.8C166.5 7.4 155.3 0 142 0c-12 0-22.4 6.1-28.1 15.3C109.7 12.6 104.6 11 99 11c-14.2 0-25.8 10.2-27.7 23.4C67.5 32.3 63 31 58 31c-13.8 0-25 10.1-26 23-7.8 1.5-14 7.7-14 15.2 0 1 0 .8 14-7.2z"
        fill="currentColor"
      />
    </Box>
  );
}

export function HeroPanelSkyTouches({ active }) {
  if (!active) return null;

  return (
    <Box
      aria-hidden="true"
      sx={{
        position: 'absolute',
        inset: 0,
        pointerEvents: 'none',
        overflow: 'hidden',
        zIndex: 1,
      }}
    >
      {/* Slow drifting clouds inside the right hero panel sky */}
      <Box
        component={motion.div}
        initial={{ x: '-25%', opacity: 0.24 }}
        animate={{ x: '115%', opacity: [0.2, 0.32, 0.2] }}
        transition={{ duration: 48, repeat: Infinity, ease: 'linear' }}
        sx={(theme) => ({
          position: 'absolute',
          top: '6%',
          left: 0,
          color: alpha(theme.palette.common.white, 0.75),
        })}
      >
        <CloudSvg width={170} />
      </Box>

      {/* Distant birds gliding across the upper sky */}
      <Box
        component={motion.div}
        initial={{ x: '-12%', y: 0, opacity: 0 }}
        animate={{
          x: ['-12%', '48%', '112%'],
          y: [0, -10, -3],
          opacity: [0, 0.6, 0.6, 0],
        }}
        transition={{
          duration: 12,
          delay: 2.5,
          repeat: Infinity,
          repeatDelay: 18,
          ease: 'easeInOut',
        }}
        sx={(theme) => ({
          position: 'absolute',
          top: '12%',
          left: 0,
          display: 'flex',
          alignItems: 'center',
          gap: 1.25,
          color: alpha(theme.palette.navy.main, 0.55),
        })}
      >
        <BirdSvg size={14} />
        <Box sx={{ mt: 0.75 }}>
          <BirdSvg size={11} />
        </Box>
      </Box>

      {/* Periodic gentle paper plane across the upper sky of the hero panel */}
      <Box
        component={motion.div}
        initial={{ x: '-10%', y: 34, rotate: -10, opacity: 0 }}
        animate={{
          x: ['-10%', '50%', '112%'],
          y: [34, 16, 6],
          rotate: [-10, -13, -16],
          opacity: [0, 0.9, 0.9, 0],
        }}
        transition={{
          duration: 4.2,
          delay: 1.0,
          repeat: Infinity,
          repeatDelay: 16,
          ease: 'easeInOut',
        }}
        sx={(theme) => ({
          position: 'absolute',
          top: '5%',
          left: 0,
          color: theme.palette.common.white,
          filter: `drop-shadow(0 2px 6px ${alpha(theme.palette.navy.main, 0.2)})`,
        })}
      >
        <PaperPlaneSvg size={20} />
      </Box>
    </Box>
  );
}
