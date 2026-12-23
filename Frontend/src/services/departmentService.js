import apiClient from '../api/apiClient';

export const departmentService = {
  async getAll() {
    const { data } = await apiClient.get('/api/departments');
    return data;
  },

  async getById(id) {
    const { data } = await apiClient.get(`/api/departments/${id}`);
    return data;
  },

  async create(payload) {
    const { data } = await apiClient.post('/api/departments', payload);
    return data;
  },

  async initializeDefaults() {
    const { data } = await apiClient.post('/api/departments/initialize-defaults');
    return data;
  },

  async update(id, payload) {
    const { data } = await apiClient.put(`/api/departments/${id}`, payload);
    return data;
  },

  async remove(id) {
    await apiClient.delete(`/api/departments/${id}`);
  },
};
