import apiClient from '../api/apiClient';

export const authService = {
  async getMe(accessToken) {
    const config = {
      timeout: 8000,
      ...(accessToken ? { headers: { Authorization: `Bearer ${accessToken}` } } : {}),
    };
    const { data } = await apiClient.get('/api/auth/me', config);
    return data;
  },
};
