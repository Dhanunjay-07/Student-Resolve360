import { alpha, createTheme } from '@mui/material/styles';

const COLORS = {
  primary: '#1F7A4C',
  primaryLight: '#3B9B68',
  primaryDark: '#155A37',
  navy: '#111827',
  navySurface: '#F3F7F4',
  success: '#2E7D4F',
  warning: '#E9B44C',
  warningInk: '#6E4C08',
  error: '#D64545',
  teal: '#0F766E',
  page: '#FFFFFF',
  paper: '#FFFFFF',
  surfaceSubtle: '#F6F9F7',
  textSecondary: '#526058',
  border: '#E4EAE6',
};

const HEADING_FONT = '"Bricolage Grotesque", "Figtree", sans-serif';
const BODY_FONT = '"Figtree", sans-serif';

const theme = createTheme({
  spacing: 8,
  palette: {
    mode: 'light',
    primary: {
      main: COLORS.primary,
      light: COLORS.primaryLight,
      dark: COLORS.primaryDark,
      contrastText: '#FFFFFF',
    },
    secondary: {
      main: COLORS.teal,
      light: '#149085',
      dark: '#0B5B55',
      contrastText: '#FFFFFF',
    },
    success: {
      main: COLORS.success,
      contrastText: '#FFFFFF',
    },
    warning: {
      main: COLORS.warning,
      dark: COLORS.warningInk,
      contrastText: COLORS.navy,
    },
    error: {
      main: COLORS.error,
      contrastText: '#FFFFFF',
    },
    info: {
      main: COLORS.primary,
      contrastText: '#FFFFFF',
    },
    navy: {
      main: COLORS.navy,
      light: COLORS.navySurface,
      contrastText: '#FFFFFF',
    },
    background: {
      default: COLORS.page,
      paper: COLORS.paper,
      subtle: COLORS.surfaceSubtle,
    },
    text: {
      primary: COLORS.navy,
      secondary: COLORS.textSecondary,
    },
    divider: COLORS.border,
  },
  typography: {
    fontFamily: BODY_FONT,
    fontSize: 16,
    h1: {
      fontFamily: HEADING_FONT,
      fontWeight: 600,
      letterSpacing: '-0.02em',
    },
    h2: {
      fontFamily: HEADING_FONT,
      fontWeight: 600,
      letterSpacing: '-0.02em',
    },
    h3: {
      fontFamily: HEADING_FONT,
      fontWeight: 600,
      letterSpacing: '-0.015em',
    },
    h4: {
      fontFamily: HEADING_FONT,
      fontWeight: 600,
      fontSize: '1.625rem',
      lineHeight: 1.25,
      letterSpacing: '-0.015em',
    },
    h5: {
      fontFamily: HEADING_FONT,
      fontWeight: 600,
      fontSize: '1.25rem',
      lineHeight: 1.3,
      letterSpacing: '-0.01em',
    },
    h6: {
      fontFamily: HEADING_FONT,
      fontWeight: 600,
      fontSize: '1.0625rem',
      lineHeight: 1.35,
    },
    subtitle1: {
      fontFamily: HEADING_FONT,
      fontWeight: 500,
    },
    subtitle2: {
      fontFamily: HEADING_FONT,
      fontWeight: 600,
      fontSize: '0.875rem',
    },
    body1: {
      fontSize: '1rem',
      lineHeight: 1.55,
    },
    body2: {
      fontSize: '0.875rem',
      lineHeight: 1.5,
    },
    button: {
      fontFamily: BODY_FONT,
      fontWeight: 600,
      textTransform: 'none',
    },
  },
  shape: {
    borderRadius: 12,
  },
  shadows: [
    'none',
    '0 1px 2px rgba(11, 27, 51, 0.04)',
    '0 2px 8px rgba(11, 27, 51, 0.05)',
    '0 4px 14px rgba(11, 27, 51, 0.06)',
    '0 8px 24px rgba(11, 27, 51, 0.08)',
    '0 14px 36px rgba(11, 27, 51, 0.12)',
    ...Array(19).fill('0 14px 36px rgba(11, 27, 51, 0.12)'),
  ],
  components: {
    MuiCssBaseline: {
      styleOverrides: {
        body: {
          backgroundColor: COLORS.page,
          color: COLORS.navy,
        },
      },
    },
    MuiPaper: {
      defaultProps: {
        elevation: 1,
      },
      styleOverrides: {
        root: {
          borderRadius: 16,
          border: `1px solid ${COLORS.border}`,
          backgroundImage: 'none',
        },
      },
    },
    MuiCard: {
      defaultProps: {
        elevation: 1,
      },
      styleOverrides: {
        root: {
          borderRadius: 16,
          border: `1px solid ${COLORS.border}`,
          backgroundImage: 'none',
        },
      },
    },
    MuiAppBar: {
      defaultProps: {
        elevation: 0,
      },
      styleOverrides: {
        root: {
          border: 'none',
          borderRadius: 0,
          borderBottom: `1px solid ${COLORS.border}`,
          backgroundColor: alpha(COLORS.paper, 0.94),
          backdropFilter: 'blur(8px)',
        },
      },
    },
    MuiDrawer: {
      styleOverrides: {
        paper: {
          border: 'none',
          borderRadius: 0,
          backgroundColor: COLORS.paper,
          color: COLORS.navy,
          borderRight: `1px solid ${COLORS.border}`,
        },
      },
    },
    MuiDialog: {
      defaultProps: {
        scroll: 'paper',
      },
      styleOverrides: {
        paper: {
          borderRadius: 16,
          boxShadow: '0 18px 44px rgba(11, 27, 51, 0.16)',
        },
      },
    },
    MuiMenu: {
      styleOverrides: {
        paper: {
          borderRadius: 12,
          boxShadow: '0 8px 24px rgba(11, 27, 51, 0.10)',
        },
      },
    },
    MuiButton: {
      defaultProps: {
        disableElevation: true,
      },
      styleOverrides: {
        root: {
          borderRadius: 12,
          textTransform: 'none',
          fontWeight: 600,
          paddingInline: 16,
          minHeight: 40,
          transition: 'transform 160ms ease, background-color 160ms ease, border-color 160ms ease',
          '&:active': {
            transform: 'scale(0.99)',
          },
          '@media (prefers-reduced-motion: reduce)': {
            transition: 'none',
            '&:active': {
              transform: 'none',
            },
          },
        },
        sizeSmall: {
          minHeight: 34,
          paddingInline: 12,
          borderRadius: 10,
        },
        sizeLarge: {
          minHeight: 46,
          paddingInline: 20,
        },
      },
    },
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          borderRadius: 12,
          backgroundColor: COLORS.paper,
          '& .MuiOutlinedInput-notchedOutline': {
            borderColor: COLORS.border,
          },
          '&:hover .MuiOutlinedInput-notchedOutline': {
            borderColor: alpha(COLORS.primary, 0.45),
          },
          '&.Mui-focused .MuiOutlinedInput-notchedOutline': {
            borderWidth: 1.5,
          },
        },
      },
    },
    MuiTabs: {
      styleOverrides: {
        indicator: {
          height: 2.5,
          borderRadius: 2,
        },
      },
    },
    MuiTab: {
      styleOverrides: {
        root: {
          textTransform: 'none',
          fontWeight: 600,
          fontSize: '0.9375rem',
          minHeight: 44,
        },
      },
    },
    MuiChip: {
      styleOverrides: {
        root: {
          borderRadius: 10,
          fontWeight: 600,
        },
      },
    },
    MuiAlert: {
      styleOverrides: {
        root: {
          borderRadius: 12,
          alignItems: 'center',
        },
        standardWarning: {
          backgroundColor: alpha(COLORS.warning, 0.16),
          color: COLORS.warningInk,
          border: `1px solid ${alpha(COLORS.warning, 0.4)}`,
          '& .MuiAlert-icon': {
            color: COLORS.warningInk,
          },
        },
      },
    },
    MuiTableContainer: {
      styleOverrides: {
        root: {
          overflowX: 'auto',
        },
      },
    },
    MuiTableCell: {
      styleOverrides: {
        head: {
          fontWeight: 600,
          fontSize: '0.75rem',
          textTransform: 'uppercase',
          letterSpacing: '0.05em',
          color: COLORS.textSecondary,
          backgroundColor: COLORS.surfaceSubtle,
          borderBottom: `1px solid ${COLORS.border}`,
          whiteSpace: 'nowrap',
          paddingBlock: 12,
        },
        body: {
          fontSize: '0.875rem',
          borderBottom: `1px solid ${COLORS.border}`,
          paddingBlock: 12,
        },
      },
    },
    MuiTableRow: {
      styleOverrides: {
        root: {
          '&:last-child td': {
            borderBottom: 0,
          },
        },
      },
    },
    MuiTooltip: {
      styleOverrides: {
        tooltip: {
          backgroundColor: COLORS.navy,
          fontSize: '0.75rem',
          borderRadius: 8,
        },
      },
    },
  },
});

export default theme;
