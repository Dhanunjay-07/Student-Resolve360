import apiClient from '../api/apiClient';

export const taskService = {
  async getAll() {
    const { data } = await apiClient.get('/api/tasks');
    return data;
  },

  async getById(id) {
    const { data } = await apiClient.get(`/api/tasks/${id}`);
    return data;
  },

  async create(payload) {
    const { data } = await apiClient.post('/api/tasks', payload);
    return data;
  },

  async update(id, payload) {
    const { data } = await apiClient.put(`/api/tasks/${id}`, payload);
    return data;
  },

  async remove(id) {
    await apiClient.delete(`/api/tasks/${id}`);
  },

  async start(taskId) {
    const { data } = await apiClient.post(`/api/workflow/tasks/${taskId}/start`);
    return data;
  },

  async complete(taskId) {
    const { data } = await apiClient.post(`/api/workflow/tasks/${taskId}/complete`);
    return data;
  },

  async block(taskId) {
    const { data } = await apiClient.post(`/api/workflow/tasks/${taskId}/block`);
    return data;
  },

  async canProceed(taskId) {
    const { data } = await apiClient.get(`/api/workflow/tasks/${taskId}/can-proceed`);
    return data;
  },
};
