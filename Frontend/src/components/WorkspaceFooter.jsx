import { Box, Grid, Link, Stack, Typography } from '@mui/material';
import { alpha } from '@mui/material/styles';
import { formatLabel } from '../constants';

export default function WorkspaceFooter({
  navItems = [],
  onNavigate,
  onSignOut,
  aiStatus,
  role,
}) {
  const half = Math.ceil(navItems.length / 2);
  const workspaceLinks = navItems.slice(0, Math.max(half, 3));
  const deskLinks = navItems.slice(Math.max(half, 3));

  const aiHealthy = !aiStatus?.checked || (aiStatus.ok && aiStatus.gemini);
  const statusText = !aiStatus?.checked
    ? 'Checking workspace status'
    : aiHealthy
    ? 'All systems normal'
    : 'Core desk normal · AI offline';

  return (
    <Box
      component="footer"
      sx={(theme) => ({
        mt: 6,
        pt: { xs: 5, sm: 7 },
        pb: 0,
        borderTop: `1px solid ${theme.palette.divider}`,
        bgcolor: theme.palette.background.subtle,
        overflow: 'hidden',
      })}
    >
      <Box
        sx={{
          maxWidth: 1320,
          mx: 'auto',
          px: { xs: 2, sm: 3, lg: 4 },
        }}
      >
        <Grid container spacing={4} sx={{ justifyContent: 'space-between' }}>
          {/* Left brand + description + status dot */}
          <Grid size={{ xs: 12, md: 5 }}>
            <Typography variant="h5" fontWeight={600} sx={{ color: 'text.primary' }}>
              Resolve360
            </Typography>
            <Typography
              variant="body2"
              color="text.secondary"
              sx={{ mt: 1.5, maxWidth: 340, lineHeight: 1.65 }}
            >
              The campus workspace where student issues are triaged, routed, and
              tracked to resolution.
            </Typography>

            <Stack
              direction="row"
              spacing={1}
              sx={{ alignItems: 'center', mt: 2.5 }}
            >
              <Box
                sx={(theme) => ({
                  width: 8,
                  height: 8,
                  borderRadius: '50%',
                  bgcolor: aiHealthy
                    ? theme.palette.primary.main
                    : theme.palette.warning.main,
                  flexShrink: 0,
                })}
              />
              <Typography variant="caption" color="text.secondary" fontWeight={500}>
                {statusText}
              </Typography>
            </Stack>
          </Grid>

          {/* Right working navigation columns */}
          <Grid size={{ xs: 12, md: 6 }}>
            <Grid container spacing={4}>
              <Grid size={{ xs: 6, sm: 6 }}>
                <Typography
                  variant="caption"
                  sx={{
                    display: 'block',
                    mb: 1.75,
                    fontWeight: 600,
                    letterSpacing: '0.09em',
                    color: 'text.secondary',
                  }}
                >
                  WORKSPACE
                </Typography>
                <Stack spacing={1.25}>
                  {workspaceLinks.map((item) => (
                    <Link
                      key={item.path}
                      component="button"
                      type="button"
                      underline="none"
                      onClick={() => onNavigate?.(item.path)}
                      sx={(theme) => ({
                        textAlign: 'left',
                        fontSize: '0.9rem',
                        color: theme.palette.text.secondary,
                        fontWeight: 500,
                        '&:hover': { color: theme.palette.primary.dark },
                      })}
                    >
                      {item.label}
                    </Link>
                  ))}
                </Stack>
              </Grid>

              <Grid size={{ xs: 6, sm: 6 }}>
                <Typography
                  variant="caption"
                  sx={{
                    display: 'block',
                    mb: 1.75,
                    fontWeight: 600,
                    letterSpacing: '0.09em',
                    color: 'text.secondary',
                  }}
                >
                  {role ? `${formatLabel(role).toUpperCase()} DESK` : 'DESK'}
                </Typography>
                <Stack spacing={1.25}>
                  {deskLinks.map((item) => (
                    <Link
                      key={item.path}
                      component="button"
                      type="button"
                      underline="none"
                      onClick={() => onNavigate?.(item.path)}
                      sx={(theme) => ({
                        textAlign: 'left',
                        fontSize: '0.9rem',
                        color: theme.palette.text.secondary,
                        fontWeight: 500,
                        '&:hover': { color: theme.palette.primary.dark },
                      })}
                    >
                      {item.label}
                    </Link>
                  ))}
                  {onSignOut && (
                    <Link
                      component="button"
                      type="button"
                      underline="none"
                      onClick={onSignOut}
                      sx={(theme) => ({
                        textAlign: 'left',
                        fontSize: '0.9rem',
                        color: theme.palette.text.secondary,
                        fontWeight: 500,
                        '&:hover': { color: theme.palette.error.main },
                      })}
                    >
                      Sign out
                    </Link>
                  )}
                </Stack>
              </Grid>
            </Grid>
          </Grid>
        </Grid>

        {/* Bottom metadata line */}
        <Stack
          direction="row"
          spacing={3}
          sx={{
            flexWrap: 'wrap',
            alignItems: 'center',
            mt: { xs: 4, sm: 5 },
            mb: { xs: 2, sm: 3 },
          }}
        >
          <Typography
            variant="caption"
            color="text.secondary"
            sx={{ fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace' }}
          >
            © {new Date().getFullYear()} Resolve360
          </Typography>
        </Stack>
      </Box>

      {/* Clipped oversized watermark wordmark */}
      <Box
        aria-hidden="true"
        sx={{
          maxWidth: 1360,
          mx: 'auto',
          px: { xs: 1.5, sm: 3 },
          overflow: 'hidden',
          userSelect: 'none',
          pointerEvents: 'none',
        }}
      >
        <Typography
          sx={(theme) => ({
            fontFamily: theme.typography.h1.fontFamily,
            fontSize: { xs: '3.6rem', sm: '6.5rem', md: '9.5rem', lg: '11rem' },
            fontWeight: 600,
            lineHeight: 0.78,
            letterSpacing: '-0.04em',
            mb: '-0.12em',
            background: `linear-gradient(180deg, ${alpha(
              theme.palette.text.primary,
              0.16
            )} 0%, ${alpha(theme.palette.text.primary, 0.04)} 78%, transparent 100%)`,
            WebkitBackgroundClip: 'text',
            WebkitTextFillColor: 'transparent',
            backgroundClip: 'text',
            whiteSpace: 'nowrap',
          })}
        >
          Resolve360
        </Typography>
      </Box>
    </Box>
  );
}
