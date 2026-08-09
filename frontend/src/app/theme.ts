import { createTheme } from '@mui/material/styles'

export const theme = createTheme({
  palette: { primary: { main: '#15517a' }, secondary: { main: '#a63d40' }, background: { default: '#f4f7f9' } },
  shape: { borderRadius: 12 },
  typography: { fontFamily: 'Inter, Noto Sans Telugu, system-ui, sans-serif', h1: { fontSize: 'clamp(2rem, 6vw, 3.5rem)', fontWeight: 700 }, h2: { fontWeight: 700 } },
  components: { MuiButton: { styleOverrides: { root: { minHeight: 44, textTransform: 'none', fontWeight: 700 } } } },
})
