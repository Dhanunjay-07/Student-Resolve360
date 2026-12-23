import apiClient from '../api/apiClient';

export const userService = {
  async getAll() {
    const { data } = await apiClient.get('/api/users');
    return data;
  },

  async getById(id) {
    const { data } = await apiClient.get(`/api/users/${id}`);
    return data;
  },

  async getByEmail(email) {
    const { data } = await apiClient.get('/api/users/by-email', {
      params: { email },
    });
    return data;
  },

  async create(payload) {
    const { data } = await apiClient.post('/api/users', payload);
    return data;
  },

  async update(id, payload) {
    const { data } = await apiClient.put(`/api/users/${id}`, payload);
    return data;
  },

  async updateStatus(id, active) {
    const { data } = await apiClient.patch(`/api/users/${id}/status`, { active });
    return data;
  },

  async remove(id) {
    await apiClient.delete(`/api/users/${id}`);
  },
};
