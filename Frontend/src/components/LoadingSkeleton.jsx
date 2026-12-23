import { Box, Grid, Paper, Skeleton, Stack } from '@mui/material';

export function TableSkeleton({ rows = 5, columns = 5 }) {
  return (
    <Paper sx={{ p: 2.5 }}>
      <Stack spacing={1.5}>
        <Skeleton variant="rounded" height={36} />
        {Array.from({ length: rows }).map((_, rowIdx) => (
          <Box key={rowIdx} sx={{ display: 'flex', gap: 2 }}>
            {Array.from({ length: columns }).map((__, colIdx) => (
              <Skeleton
                key={colIdx}
                variant="text"
                height={28}
                sx={{ flex: colIdx === 1 ? 2 : 1 }}
              />
            ))}
          </Box>
        ))}
      </Stack>
    </Paper>
  );
}

export function DashboardSkeleton({ cards = 4, rows = 5 }) {
  return (
    <Box>
      <Grid container spacing={2.5} sx={{ mb: 3 }}>
        {Array.from({ length: cards }).map((_, idx) => (
          <Grid key={idx} size={{ xs: 12, sm: 6, md: 3 }}>
            <Paper sx={{ p: 2.5 }}>
              <Skeleton variant="text" width="55%" height={20} />
              <Skeleton variant="text" width="35%" height={40} sx={{ mt: 1 }} />
              <Skeleton variant="text" width="70%" height={16} sx={{ mt: 0.5 }} />
            </Paper>
          </Grid>
        ))}
      </Grid>
      <TableSkeleton rows={rows} columns={6} />
    </Box>
  );
}

export function DetailSkeleton() {
  return (
    <Grid container spacing={3}>
      <Grid size={{ xs: 12, md: 7 }}>
        <Paper sx={{ p: 3 }}>
          <Stack direction="row" spacing={1} mb={2}>
            <Skeleton variant="rounded" width={88} height={26} />
            <Skeleton variant="rounded" width={72} height={26} />
          </Stack>
          <Skeleton variant="text" width="40%" height={24} />
          <Skeleton variant="rounded" height={110} sx={{ my: 2 }} />
          <Grid container spacing={2}>
            {Array.from({ length: 6 }).map((_, idx) => (
              <Grid key={idx} size={{ xs: 6 }}>
                <Skeleton variant="text" width="40%" height={16} />
                <Skeleton variant="text" width="75%" height={22} />
              </Grid>
            ))}
          </Grid>
        </Paper>
      </Grid>
      <Grid size={{ xs: 12, md: 5 }}>
        <Paper sx={{ p: 3 }}>
          <Skeleton variant="text" width="55%" height={28} />
          <Skeleton variant="rounded" height={140} sx={{ mt: 2 }} />
        </Paper>
      </Grid>
    </Grid>
  );
}
