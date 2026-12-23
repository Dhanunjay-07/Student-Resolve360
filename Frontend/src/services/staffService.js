import apiClient from '../api/apiClient';

export const staffService = {
  async getAll() {
    const { data } = await apiClient.get('/api/staff');
    return data;
  },

  async getDirectory() {
    const { data } = await apiClient.get('/api/staff/directory');
    return data;
  },

  async getById(id) {
    const { data } = await apiClient.get(`/api/staff/${id}`);
    return data;
  },

  async create(payload) {
    const { data } = await apiClient.post('/api/staff', payload);
    return data;
  },

  async update(id, payload) {
    const { data } = await apiClient.put(`/api/staff/${id}`, payload);
    return data;
  },

  async remove(id) {
    await apiClient.delete(`/api/staff/${id}`);
  },
};
