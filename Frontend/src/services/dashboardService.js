import apiClient from '../api/apiClient';

export const dashboardService = {
  async getStats() {
    const { data } = await apiClient.get('/api/dashboard/stats');
    return data;
  },

  async getUserDashboard(userId) {
    const { data } = await apiClient.get(`/api/dashboard/users/${userId}`);
    return data;
  },
};
