import { Box, Paper, Stack, Typography } from '@mui/material';
import { alpha, useTheme } from '@mui/material/styles';

export default function StatusBreakdownCard({
  title = 'Request Status Overview',
  items = [],
  total = 0,
}) {
  const theme = useTheme();
  const visibleItems = items.filter((item) => item.count > 0);

  if (!total || visibleItems.length === 0) return null;

  const resolveToneColor = (tone) => {
    if (tone === 'teal') return theme.palette.secondary.main;
    if (tone === 'neutral') return theme.palette.text.secondary;
    return theme.palette[tone]?.main || theme.palette.primary.main;
  };

  return (
    <Paper sx={{ p: 2.5, mb: 3 }}>
      <Box
        sx={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'baseline',
          mb: 1.5,
          gap: 1,
          flexWrap: 'wrap',
        }}
      >
        <Typography variant="h6">{title}</Typography>
        <Typography
          variant="caption"
          color="text.secondary"
          sx={{ fontVariantNumeric: 'tabular-nums' }}
        >
          {total} total requests
        </Typography>
      </Box>

      {/* Proportional horizontal stacked bar */}
      <Box
        sx={{
          display: 'flex',
          height: 10,
          borderRadius: 999,
          overflow: 'hidden',
          bgcolor: alpha(theme.palette.navy.main, 0.06),
          gap: '2px',
          mb: 2,
        }}
      >
        {visibleItems.map((item) => {
          const pct = Math.max(3, (item.count / total) * 100);
          const color = resolveToneColor(item.tone);
          return (
            <Box
              key={item.label}
              title={`${item.label}: ${item.count}`}
              sx={{
                width: `${pct}%`,
                bgcolor: color,
                transition: 'width 240ms ease',
              }}
            />
          );
        })}
      </Box>

      {/* Legend */}
      <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 1.5 }}>
        {items.map((item) => {
          const color = resolveToneColor(item.tone);
          return (
            <Box
              key={item.label}
              sx={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 0.75,
                px: 1.25,
                py: 0.5,
                borderRadius: 999,
                bgcolor: alpha(color, 0.08),
              }}
            >
              <Box
                sx={{
                  width: 8,
                  height: 8,
                  borderRadius: '50%',
                  bgcolor: color,
                }}
              />
              <Typography variant="caption" fontWeight={600} color="text.primary">
                {item.label}
              </Typography>
              <Typography
                variant="caption"
                color="text.secondary"
                sx={{ fontVariantNumeric: 'tabular-nums', fontWeight: 600 }}
              >
                {item.count}
              </Typography>
            </Box>
          );
        })}
      </Stack>
    </Paper>
  );
}
