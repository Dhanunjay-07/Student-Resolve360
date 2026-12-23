import apiClient from '../api/apiClient';

export const analyticsService = {
  async getOverview(params = {}) {
    const query = {};
    if (params.departmentId) query.departmentId = params.departmentId;
    if (typeof params.unassigned === 'boolean') query.unassigned = params.unassigned;
    const { data } = await apiClient.get('/api/analytics/overview', { params: query });
    return data;
  },
};
