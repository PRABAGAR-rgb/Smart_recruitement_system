import axiosClient from './axiosClient';

export const profileApi = {
  async getCandidateProfile() {
    const response = await axiosClient.get('/candidate/profile');
    return response.data;
  },

  async updateCandidateProfile(payload) {
    const response = await axiosClient.put('/candidate/profile', payload);
    return response.data;
  },

  async uploadCandidateProfilePicture(file) {
    const formData = new FormData();
    formData.append('file', file);
    const response = await axiosClient.post('/candidate/profile/picture', formData);
    return response.data;
  },

  async deleteCandidateProfilePicture() {
    const response = await axiosClient.delete('/candidate/profile/picture');
    return response.data;
  },

  async getRecruiterProfile() {
    const response = await axiosClient.get('/recruiter/profile');
    return response.data;
  },

  async updateRecruiterProfile(payload) {
    const response = await axiosClient.put('/recruiter/profile', payload);
    return response.data;
  },

  async uploadRecruiterProfilePicture(file) {
    const formData = new FormData();
    formData.append('file', file);
    const response = await axiosClient.post('/recruiter/profile/picture', formData);
    return response.data;
  },

  async deleteRecruiterProfilePicture() {
    const response = await axiosClient.delete('/recruiter/profile/picture');
    return response.data;
  },

  async getInterviewerProfile() {
    const response = await axiosClient.get('/interviewer/profile');
    return response.data;
  },

  async updateInterviewerProfile(payload) {
    const response = await axiosClient.put('/interviewer/profile', payload);
    return response.data;
  },

  async uploadInterviewerProfilePicture(file) {
    const formData = new FormData();
    formData.append('file', file);
    const response = await axiosClient.post('/interviewer/profile/picture', formData);
    return response.data;
  },

  async deleteInterviewerProfilePicture() {
    const response = await axiosClient.delete('/interviewer/profile/picture');
    return response.data;
  },

  async listUsers(roleFilter = '') {
    const params = roleFilter ? { role: roleFilter } : {};
    const response = await axiosClient.get('/admin/users', { params });
    return response.data;
  },

  async searchUsers(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    );
    const response = await axiosClient.get('/admin/users/search', { params });
    return response.data;
  },

  async getUserDetail(userId) {
    const response = await axiosClient.get(`/admin/users/${userId}`);
    return response.data;
  },

  async createUser(payload) {
    const response = await axiosClient.post('/admin/users', payload);
    return response.data;
  },

  async updateUserStatus(userId, active) {
    const response = await axiosClient.patch(`/admin/users/${userId}/status`, { active });
    return response.data;
  },

  async updateUserRole(userId, payload) {
    const response = await axiosClient.patch(`/admin/users/${userId}/role`, payload);
    return response.data;
  },

  async getSettings() {
    const response = await axiosClient.get('/admin/settings');
    return response.data;
  },

  async updateSettings(payload) {
    const response = await axiosClient.put('/admin/settings', payload);
    return response.data;
  },

  async listAuditLogs(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    );
    const response = await axiosClient.get('/admin/audit-logs', { params });
    return response.data;
  },

  async listCompanies() {
    const response = await axiosClient.get('/admin/companies');
    return response.data;
  },

  async listRecruiters() {
    const response = await axiosClient.get('/admin/recruiters');
    return response.data;
  },

  async getCandidateEmailChangeStatus() {
    const response = await axiosClient.get('/candidate/profile/email-change');
    return response.data;
  },

  async requestCandidateEmailChange(newEmail) {
    const response = await axiosClient.post('/candidate/profile/email-change/request', { newEmail });
    return response.data;
  },

  async resendCandidateEmailChange() {
    const response = await axiosClient.post('/candidate/profile/email-change/resend');
    return response.data;
  },

  async cancelCandidateEmailChange() {
    const response = await axiosClient.post('/candidate/profile/email-change/cancel');
    return response.data;
  },

  async verifyCandidateEmailChange(code) {
    const response = await axiosClient.post('/candidate/profile/email-change/verify', { code });
    return response.data;
  },

  async getCandidateDeleteAccountStatus() {
    const response = await axiosClient.get('/candidate/profile/delete-account');
    return response.data;
  },

  async requestCandidateAccountDeletion(currentPassword, confirmationText) {
    const response = await axiosClient.post('/candidate/profile/delete-account/request', {
      currentPassword,
      confirmationText,
    });
    return response.data;
  },

  async resendCandidateAccountDeletion() {
    const response = await axiosClient.post('/candidate/profile/delete-account/resend');
    return response.data;
  },

  async cancelCandidateAccountDeletion() {
    const response = await axiosClient.post('/candidate/profile/delete-account/cancel');
    return response.data;
  },

  async confirmCandidateAccountDeletion(code) {
    const response = await axiosClient.post('/candidate/profile/delete-account/confirm', { code });
    return response.data;
  },
};
