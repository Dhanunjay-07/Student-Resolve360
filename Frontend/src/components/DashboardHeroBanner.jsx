import { Box, Chip, Stack, Typography } from '@mui/material';
import { alpha } from '@mui/material/styles';
import { Check, SmartToyOutlined } from '@mui/icons-material';
import { motion, useReducedMotion } from 'motion/react';
import campusHero from '../assets/campus-hero.webp';

export default function DashboardHeroBanner({
  eyebrow,
  title,
  subtitle,
  action,
  secondaryAction,
  previewMetrics,
}) {
  const shouldReduceMotion = useReducedMotion();
  const metricItems = Array.isArray(previewMetrics?.items)
    ? previewMetrics.items
    : [];

  return (
    <Box
      sx={(theme) => ({
        position: 'relative',
        mb: 4,
        pt: { xs: 3.5, sm: 4.5, md: 5 },
        pb: 0,
        px: { xs: 2, sm: 3, md: 4 },
        borderRadius: 4,
        overflow: 'hidden',
        border: `1px solid ${theme.palette.divider}`,
        background:
          'linear-gradient(180deg, #E7F3EC 0%, #F3F9F5 48%, #FFFFFF 100%)',
      })}
    >
      {/* Top centered copy & CTA */}
      <Box
        sx={{
          position: 'relative',
          zIndex: 2,
          maxWidth: 680,
          mx: 'auto',
          textAlign: 'center',
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
        }}
      >
        <Chip
          icon={<SmartToyOutlined sx={{ fontSize: 15, color: 'primary.main' }} />}
          label={eyebrow ? `Works with Gemini AI · ${eyebrow}` : 'Works with Gemini AI'}
          size="small"
          sx={(theme) => ({
            mb: 2.25,
            px: 0.75,
            height: 28,
            borderRadius: 999,
            bgcolor: '#FFFFFF',
            color: theme.palette.text.primary,
            border: `1px solid ${theme.palette.divider}`,
            boxShadow: '0 2px 10px rgba(17, 24, 39, 0.05)',
            fontSize: '0.76rem',
            fontWeight: 500,
          })}
        />

        <Typography
          variant="h1"
          sx={{
            fontSize: { xs: '1.95rem', sm: '2.75rem', md: '3.25rem' },
            fontWeight: 600,
            lineHeight: 1.07,
            letterSpacing: '-0.03em',
            color: 'text.primary',
            overflowWrap: 'anywhere',
          }}
        >
          {title}
        </Typography>

        {subtitle && (
          <Typography
            variant="body1"
            color="text.secondary"
            sx={{
              mt: 1.5,
              maxWidth: 500,
              fontSize: { xs: '0.95rem', sm: '1.02rem' },
              lineHeight: 1.55,
            }}
          >
            {subtitle}
          </Typography>
        )}

        {(action || secondaryAction) && (
          <Stack
            direction="row"
            spacing={1.5}
            sx={{
              mt: 2.75,
              justifyContent: 'center',
              alignItems: 'center',
              flexWrap: 'wrap',
              gap: 1.5,
            }}
          >
            {action}
            {secondaryAction}
          </Stack>
        )}
      </Box>

      {/* Floating Frosted Workspace Canvas Preview */}
      <Box
        component={motion.div}
        initial={shouldReduceMotion ? false : { opacity: 0, y: 18 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
        sx={{
          position: 'relative',
          zIndex: 2,
          maxWidth: 660,
          mx: 'auto',
          mt: { xs: 3.5, sm: 4.5 },
          mb: { xs: 3, sm: 4 },
          p: { xs: 2, sm: 2.5 },
          borderRadius: 3,
          bgcolor: 'rgba(255, 255, 255, 0.92)',
          backdropFilter: 'blur(12px)',
          border: '1px solid rgba(255, 255, 255, 0.95)',
          boxShadow: '0 24px 56px rgba(17, 24, 39, 0.12)',
        }}
      >
        {/* Canvas Mini Top Bar */}
        <Box
          sx={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 1.5,
            mb: 2,
          }}
        >
          <Box
            sx={(theme) => ({
              display: 'inline-flex',
              alignItems: 'center',
              gap: 1,
              px: 1.25,
              py: 0.5,
              borderRadius: 999,
              bgcolor: theme.palette.background.subtle,
              border: `1px solid ${theme.palette.divider}`,
            })}
          >
            <Box
              sx={(theme) => ({
                width: 8,
                height: 8,
                borderRadius: '50%',
                bgcolor: theme.palette.primary.main,
              })}
            />
            <Typography variant="caption" fontWeight={600} color="text.primary">
              {previewMetrics?.canvasTitle || 'Resolve360 Live Workspace'}
            </Typography>
          </Box>

          <Typography variant="caption" color="text.secondary" fontWeight={500}>
            Desk:{' '}
            <Box component="span" sx={{ color: 'text.primary', fontWeight: 600 }}>
              {eyebrow || 'Workspace'}
            </Box>
          </Typography>
        </Box>

        {/* Canvas Split Cards */}
        <Box
          sx={{
            display: 'grid',
            gridTemplateColumns: { xs: '1fr', sm: '1.15fr 1fr' },
            gap: 1.5,
          }}
        >
          {/* Left Real Live Metrics Mini Frame */}
          <Box
            sx={(theme) => ({
              p: 2,
              borderRadius: 2,
              bgcolor: '#FFFFFF',
              border: `1px solid ${theme.palette.divider}`,
            })}
          >
            <Box
              sx={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                mb: 1.25,
              }}
            >
              <Typography variant="caption" color="text.secondary" fontWeight={500}>
                {previewMetrics?.frameLabel || 'Requests'}
              </Typography>
              <Typography
                variant="caption"
                color="text.secondary"
                sx={{ fontVariantNumeric: 'tabular-nums' }}
              >
                {previewMetrics?.totalLabel ?? ''}
              </Typography>
            </Box>

            <Box sx={{ display: 'flex', gap: 2.5, alignItems: 'baseline', flexWrap: 'wrap' }}>
              {metricItems.length > 0 ? (
                metricItems.map((m) => (
                  <Box key={m.label}>
                    <Typography
                      variant="h5"
                      sx={{
                        fontVariantNumeric: 'tabular-nums',
                        fontWeight: 600,
                        color:
                          m.tone === 'error'
                            ? 'error.main'
                            : m.tone === 'primary'
                            ? 'primary.main'
                            : 'text.primary',
                      }}
                    >
                      {m.value ?? 0}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      {m.label}
                    </Typography>
                  </Box>
                ))
              ) : (
                <Typography variant="body2" color="text.secondary">
                  Student intake → AI triage → SLA tracking
                </Typography>
              )}
            </Box>
          </Box>

          {/* Right Live AI & Status Feed Mini Card */}
          <Box
            sx={(theme) => ({
              p: 2,
              borderRadius: 2,
              bgcolor: '#FFFFFF',
              border: `1px solid ${theme.palette.divider}`,
              display: 'flex',
              flexDirection: 'column',
              justifyContent: 'space-between',
              gap: 1.25,
            })}
          >
            <Box>
              <Typography variant="caption" fontWeight={600} color="text.primary">
                Gemini Triage{' '}
                <Box component="span" sx={{ color: 'text.secondary', fontWeight: 400 }}>
                  #live-routing
                </Box>
              </Typography>
              <Typography
                variant="caption"
                display="block"
                color="text.secondary"
                sx={{ mt: 0.5, lineHeight: 1.45 }}
              >
                <Box component="span" sx={{ color: 'primary.main', fontWeight: 600 }}>
                  @ai-triage
                </Box>{' '}
                {previewMetrics?.feedLine ||
                  'classify priority & route to campus department cleanly.'}
              </Typography>
            </Box>

            <Stack direction="row" spacing={0.75} sx={{ alignItems: 'center' }}>
              <Typography variant="caption" fontWeight={600} color="text.primary">
                Ready
              </Typography>
              <Box
                sx={(theme) => ({
                  width: 16,
                  height: 16,
                  borderRadius: 0.75,
                  bgcolor: alpha(theme.palette.primary.main, 0.16),
                  color: theme.palette.primary.dark,
                  display: 'inline-flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                })}
              >
                <Check sx={{ fontSize: 12 }} />
              </Box>
            </Stack>
          </Box>
        </Box>
      </Box>

      {/* Foreground Rolling Green Campus Hills Overlapping Bottom */}
      <Box
        aria-hidden="true"
        sx={{
          position: 'absolute',
          left: 0,
          right: 0,
          bottom: 0,
          height: { xs: 84, sm: 108 },
          zIndex: 3,
          pointerEvents: 'none',
          userSelect: 'none',
          overflow: 'hidden',
          maskImage:
            'linear-gradient(to top, rgba(0,0,0,1) 42%, rgba(0,0,0,0.85) 68%, transparent 100%)',
          WebkitMaskImage:
            'linear-gradient(to top, rgba(0,0,0,1) 42%, rgba(0,0,0,0.85) 68%, transparent 100%)',
        }}
      >
        <Box
          component="img"
          src={campusHero}
          alt=""
          sx={{
            width: '100%',
            height: '220%',
            objectFit: 'cover',
            objectPosition: 'center 58%',
            display: 'block',
          }}
        />
      </Box>
    </Box>
  );
}
