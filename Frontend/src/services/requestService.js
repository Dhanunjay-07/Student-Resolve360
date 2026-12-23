import apiClient from '../api/apiClient';

export const requestService = {
  async getAll() {
    const { data } = await apiClient.get('/api/requests');
    return data;
  },

  async getById(id) {
    const { data } = await apiClient.get(`/api/requests/${id}`);
    return data;
  },

  async create(payload) {
    const { data } = await apiClient.post('/api/requests', payload);
    return data;
  },

  async update(id, payload) {
    const { data } = await apiClient.put(`/api/requests/${id}`, payload);
    return data;
  },

  async remove(id) {
    await apiClient.delete(`/api/requests/${id}`);
  },

  async getHistory(id) {
    const { data } = await apiClient.get(`/api/requests/${id}/history`);
    return data;
  },

  async addComment(id, { text, isInternal = false }) {
    const { data } = await apiClient.post(`/api/requests/${id}/comments`, {
      text,
      isInternal,
    });
    return data;
  },

  async uploadAttachment(id, file) {
    const formData = new FormData();
    formData.append('file', file);
    const { data } = await apiClient.post(`/api/requests/${id}/attachments`, formData, {
      headers: { 'Content-Type': undefined },
    });
    return data;
  },

  async downloadAttachment(id, attachmentId) {
    const response = await apiClient.get(
      `/api/requests/${id}/attachments/${attachmentId}`,
      { responseType: 'blob' }
    );
    return response.data;
  },
};
