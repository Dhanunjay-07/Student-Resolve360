import apiClient from '../api/apiClient';

export const routingService = {
  async assignDepartment(requestId, departmentId) {
    const { data } = await apiClient.put(
      `/api/routing/requests/${requestId}/department`,
      { departmentId }
    );
    return data;
  },

  async assignStaff(requestId, staffId) {
    const { data } = await apiClient.put(
      `/api/routing/requests/${requestId}/staff`,
      { staffId }
    );
    return data;
  },

  async autoAssign(requestId) {
    const { data } = await apiClient.post(
      `/api/routing/requests/${requestId}/auto-assign`
    );
    return data;
  },
};
