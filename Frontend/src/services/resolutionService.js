import apiClient from '../api/apiClient';

export const resolutionService = {
  async getResolved() {
    const { data } = await apiClient.get('/api/resolutions');
    return data;
  },

  async resolve(requestId, remarks) {
    const { data } = await apiClient.post(
      `/api/resolutions/requests/${requestId}/resolve`,
      { remarks }
    );
    return data;
  },

  async reopen(requestId) {
    const { data } = await apiClient.post(
      `/api/resolutions/requests/${requestId}/reopen`
    );
    return data;
  },

  async close(requestId) {
    const { data } = await apiClient.post(
      `/api/resolutions/requests/${requestId}/close`
    );
    return data;
  },
};
