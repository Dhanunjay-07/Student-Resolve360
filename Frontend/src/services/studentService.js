import apiClient from '../api/apiClient';

export const studentService = {
  async getMyProfile() {
    try {
      const { data } = await apiClient.get('/api/students/me/profile');
      return data;
    } catch (err) {
      if (err?.response?.status === 404) {
        return null;
      }
      throw err;
    }
  },

  async createMyProfile(payload) {
    const { data } = await apiClient.post('/api/students/me/profile', payload);
    return data;
  },

  async updateMyProfile(payload) {
    const { data } = await apiClient.put('/api/students/me/profile', payload);
    return data;
  },

  async getAll() {
    const { data } = await apiClient.get('/api/students');
    return data;
  },

  async getById(id) {
    const { data } = await apiClient.get(`/api/students/${id}`);
    return data;
  },

  async create(payload) {
    const { data } = await apiClient.post('/api/students', payload);
    return data;
  },

  async update(id, payload) {
    const { data } = await apiClient.put(`/api/students/${id}`, payload);
    return data;
  },

  async remove(id) {
    await apiClient.delete(`/api/students/${id}`);
  },
};
