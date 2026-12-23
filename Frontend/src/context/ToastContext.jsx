import { createContext, useCallback, useContext, useState } from 'react';
import { Box, IconButton, Snackbar, Typography } from '@mui/material';
import { Close } from '@mui/icons-material';

const ToastContext = createContext(null);

const AURA_BY_SEVERITY = {
  success: {
    border: 'rgba(134, 212, 173, 0.72)',
    bg: 'radial-gradient(75% 95% at 15% 115%, rgba(167, 243, 208, 0.52) 0%, transparent 65%), radial-gradient(75% 95% at 80% 115%, rgba(186, 230, 253, 0.45) 0%, transparent 65%), #FFFFFF',
    title: 'Saved & updated',
  },
  error: {
    border: 'rgba(244, 176, 176, 0.78)',
    bg: 'radial-gradient(75% 95% at 15% 115%, rgba(254, 202, 202, 0.55) 0%, transparent 65%), radial-gradient(75% 95% at 80% 115%, rgba(251, 207, 232, 0.45) 0%, transparent 65%), #FFFFFF',
    title: 'Action required',
  },
  warning: {
    border: 'rgba(245, 209, 145, 0.78)',
    bg: 'radial-gradient(75% 95% at 15% 115%, rgba(253, 230, 138, 0.52) 0%, transparent 65%), radial-gradient(75% 95% at 80% 115%, rgba(254, 215, 170, 0.45) 0%, transparent 65%), #FFFFFF',
    title: 'Notice',
  },
  info: {
    border: 'rgba(186, 212, 232, 0.75)',
    bg: 'radial-gradient(75% 95% at 14% 115%, rgba(246, 198, 232, 0.45) 0%, transparent 65%), radial-gradient(75% 95% at 78% 115%, rgba(173, 236, 212, 0.48) 0%, transparent 65%), #FFFFFF',
    title: 'Workspace update',
  },
};

export function ToastProvider({ children }) {
  const [toast, setToast] = useState({
    open: false,
    message: '',
    severity: 'info',
  });

  const showToast = useCallback((message, severity = 'info') => {
    setToast({ open: true, message, severity });
  }, []);

  const handleClose = (_, reason) => {
    if (reason === 'clickaway') return;
    setToast((prev) => ({ ...prev, open: false }));
  };

  const aura = AURA_BY_SEVERITY[toast.severity] || AURA_BY_SEVERITY.info;

  return (
    <ToastContext.Provider value={{ showToast }}>
      {children}
      <Snackbar
        open={toast.open}
        autoHideDuration={4000}
        onClose={handleClose}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
      >
        <Box
          role="alert"
          sx={{
            minWidth: { xs: 280, sm: 340 },
            maxWidth: 420,
            px: 2.25,
            py: 1.75,
            borderRadius: 2.5,
            border: `1px solid ${aura.border}`,
            background: aura.bg,
            boxShadow: '0 14px 36px rgba(17, 24, 39, 0.12)',
            backdropFilter: 'blur(12px)',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'flex-start',
            gap: 1.5,
          }}
        >
          <Box sx={{ minWidth: 0 }}>
            <Typography variant="subtitle2" fontWeight={600} color="text.primary">
              {aura.title}
            </Typography>
            <Typography
              variant="body2"
              color="text.secondary"
              sx={{ mt: 0.35, overflowWrap: 'anywhere' }}
            >
              {toast.message}
            </Typography>
          </Box>
          <IconButton
            size="small"
            onClick={handleClose}
            aria-label="Close notification"
            sx={{ color: 'text.secondary', mt: -0.25, mr: -0.5 }}
          >
            <Close fontSize="small" />
          </IconButton>
        </Box>
      </Snackbar>
    </ToastContext.Provider>
  );
}

export function useToast() {
  const context = useContext(ToastContext);
  if (!context) {
    throw new Error('useToast must be used within ToastProvider');
  }
  return context;
}
