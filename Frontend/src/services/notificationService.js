import apiClient from '../api/apiClient';

export const notificationService = {
  async getByUser(userId) {
    const { data } = await apiClient.get(`/api/notifications/users/${userId}`);
    return data;
  },

  async create(payload) {
    const { data } = await apiClient.post('/api/notifications', payload);
    return data;
  },

  async markAsRead(id) {
    const { data } = await apiClient.patch(`/api/notifications/${id}/read`);
    return data;
  },

  async remove(id) {
    await apiClient.delete(`/api/notifications/${id}`);
  },
};
