import apiClient from '../api/apiClient';

export const aiService = {
  async checkHealth() {
    const { data } = await apiClient.get('/api/ai/health', { timeout: 4000 });
    return data;
  },

  async analyze({ requestText, title, departments }) {
    const payload = { requestText };
    if (title) payload.title = title;
    if (departments && departments.length > 0) payload.departments = departments;
    const { data } = await apiClient.post('/api/ai/analyze', payload);
    return data;
  },

  async triage({ requestText, title, departments }) {
    const payload = { requestText };
    if (title) payload.title = title;
    if (departments && departments.length > 0) payload.departments = departments;
    const { data } = await apiClient.post('/api/ai/triage', payload);
    return data;
  },

  async analyzeRisk({ requestText, title, category, priority }) {
    const payload = { requestText };
    if (title) payload.title = title;
    if (category) payload.category = category;
    if (priority) payload.priority = priority;
    const { data } = await apiClient.post('/api/ai/risk-analysis', payload);
    return data;
  },
};
