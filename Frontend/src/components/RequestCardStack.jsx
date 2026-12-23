import { useEffect, useMemo, useState } from 'react';
import { Box, Button, IconButton, Stack, Typography } from '@mui/material';
import { alpha } from '@mui/material/styles';
import { ArrowBack, ArrowForward, OpenInNew } from '@mui/icons-material';
import { motion, useReducedMotion } from 'motion/react';
import { formatDateTime, formatLabel } from '../constants';
import StatusChip from './StatusChip';

function MintHighlight({ children }) {
  return (
    <Box
      component="span"
      sx={{
        display: 'inline',
        px: 0.65,
        py: 0.15,
        mx: 0.25,
        borderRadius: 0.75,
        bgcolor: 'rgba(16, 185, 129, 0.16)',
        color: '#065F46',
        fontWeight: 600,
        boxDecorationBreak: 'clone',
        WebkitBoxDecorationBreak: 'clone',
      }}
    >
      {children}
    </Box>
  );
}

export default function RequestCardStack({ requests = [], onOpenRequest }) {
  const shouldReduceMotion = useReducedMotion();
  const stackSource = useMemo(() => requests.slice(0, 6), [requests]);
  const [activeIndex, setActiveIndex] = useState(0);
  const [paused, setPaused] = useState(false);

  useEffect(() => {
    setActiveIndex(0);
  }, [stackSource.length]);

  useEffect(() => {
    if (shouldReduceMotion || paused || stackSource.length <= 1) return undefined;
    const timer = setInterval(() => {
      setActiveIndex((prev) => (prev + 1) % stackSource.length);
    }, 5000);
    return () => clearInterval(timer);
  }, [shouldReduceMotion, paused, stackSource.length]);

  if (stackSource.length === 0) return null;

  const visibleCount = Math.min(stackSource.length, 4);
  const orderedCards = Array.from({ length: visibleCount }, (_, offset) => {
    const idx = (activeIndex + offset) % stackSource.length;
    return { req: stackSource[idx], offset };
  });

  const handlePrev = () => {
    setActiveIndex((prev) => (prev - 1 + stackSource.length) % stackSource.length);
  };

  const handleNext = () => {
    setActiveIndex((prev) => (prev + 1) % stackSource.length);
  };

  return (
    <Box
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      sx={{
        mb: 3.5,
        pt: 4,
        pb: 1.5,
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
      }}
    >
      {/* Interactive Stacked Cards */}
      <Box
        sx={{
          position: 'relative',
          width: '100%',
          maxWidth: 480,
          height: { xs: 258, sm: 244 },
        }}
      >
        {orderedCards
          .slice()
          .reverse()
          .map(({ req, offset }) => {
            const isFront = offset === 0;
            const dept =
              req.departmentName || req.department?.departmentName || 'Support Desk';
            const staffName =
              req.assignedStaffName ||
              req.staffName ||
              req.staff?.user?.name ||
              'Awaiting Assignment';

            return (
              <Box
                key={req.id}
                component={motion.div}
                onClick={isFront ? handleNext : undefined}
                animate={
                  shouldReduceMotion
                    ? { top: -offset * 10, scale: 1 - offset * 0.05 }
                    : {
                        top: -offset * 11,
                        scale: 1 - offset * 0.05,
                        opacity: 1 - offset * 0.08,
                      }
                }
                transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
                sx={(theme) => ({
                  position: 'absolute',
                  left: 0,
                  right: 0,
                  height: '100%',
                  zIndex: visibleCount - offset,
                  transformOrigin: 'top center',
                  bgcolor: theme.palette.background.paper,
                  border: `1px solid ${theme.palette.divider}`,
                  borderRadius: 3,
                  p: { xs: 2.5, sm: 3 },
                  boxShadow: isFront
                    ? '0 20px 44px rgba(17, 24, 39, 0.1)'
                    : '0 6px 16px rgba(17, 24, 39, 0.04)',
                  display: 'flex',
                  flexDirection: 'column',
                  justifyContent: 'space-between',
                  cursor: isFront && stackSource.length > 1 ? 'pointer' : 'default',
                  userSelect: 'none',
                })}
              >
                <Box sx={{ minWidth: 0 }}>
                  <Typography
                    variant="body1"
                    sx={{
                      fontSize: '0.98rem',
                      lineHeight: 1.6,
                      color: 'text.primary',
                      display: '-webkit-box',
                      WebkitLineClamp: 3,
                      WebkitBoxOrient: 'vertical',
                      overflow: 'hidden',
                    }}
                  >
                    <MintHighlight>{req.ticketCode || `#${req.id}`}</MintHighlight>
                    {' — '}
                    {req.title}
                    {'. Routed to '}
                    <MintHighlight>{dept}</MintHighlight>
                    {'.'}
                  </Typography>

                  <Stack
                    direction="row"
                    spacing={0.75}
                    sx={{ flexWrap: 'wrap', gap: 0.75, mt: 1.75 }}
                  >
                    <StatusChip value={req.status} />
                    {req.priority && <StatusChip value={req.priority} />}
                    {req.urgency && <StatusChip value={req.urgency} />}
                  </Stack>
                </Box>

                <Box
                  sx={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'flex-end',
                    gap: 1.5,
                    pt: 1.5,
                  }}
                >
                  <Box sx={{ minWidth: 0 }}>
                    <Typography variant="subtitle2" fontWeight={600} noWrap>
                      {staffName}
                    </Typography>
                    <Typography variant="caption" color="text.secondary" noWrap display="block">
                      {formatLabel(req.category)} · {formatDateTime(req.createdAt)}
                    </Typography>
                  </Box>

                  {isFront && (
                    <Button
                      size="small"
                      variant="outlined"
                      endIcon={<OpenInNew sx={{ fontSize: 14 }} />}
                      onClick={(e) => {
                        e.stopPropagation();
                        onOpenRequest?.(req.id);
                      }}
                      sx={(theme) => ({
                        flexShrink: 0,
                        borderRadius: 999,
                        fontSize: '0.78rem',
                        borderColor: theme.palette.divider,
                        color: theme.palette.text.primary,
                        '&:hover': {
                          borderColor: theme.palette.primary.main,
                          bgcolor: alpha(theme.palette.primary.main, 0.06),
                        },
                      })}
                    >
                      Open
                    </Button>
                  )}
                </Box>
              </Box>
            );
          })}
      </Box>

      {/* Stack Controls */}
      {stackSource.length > 1 && (
        <Stack
          direction="row"
          spacing={1.25}
          sx={{ alignItems: 'center', mt: 2.25 }}
        >
          <IconButton
            size="small"
            onClick={handlePrev}
            aria-label="Previous request card"
            sx={(theme) => ({ border: `1px solid ${theme.palette.divider}` })}
          >
            <ArrowBack fontSize="small" />
          </IconButton>
          <Typography
            variant="caption"
            color="text.secondary"
            sx={{ fontVariantNumeric: 'tabular-nums', minWidth: 56, textAlign: 'center' }}
          >
            {activeIndex + 1} / {stackSource.length}
          </Typography>
          <IconButton
            size="small"
            onClick={handleNext}
            aria-label="Next request card"
            sx={(theme) => ({ border: `1px solid ${theme.palette.divider}` })}
          >
            <ArrowForward fontSize="small" />
          </IconButton>
        </Stack>
      )}
    </Box>
  );
}
