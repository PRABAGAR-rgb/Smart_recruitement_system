import axiosClient from './axiosClient';

export const governanceApi = {
  async submitCompanyRegistration(payload) {
    const response = await axiosClient.post('/company-registrations', payload);
    return response.data;
  },

  async reportPublicJob(jobId, reason) {
    const response = await axiosClient.post(`/jobs/${jobId}/report`, { reason });
    return response.data;
  },

  // Super Admin endpoints
  async getSuperAdminRoleHierarchy() {
    const response = await axiosClient.get('/super-admin/role-hierarchy');
    return response.data;
  },

  async getSuperAdminOverview() {
    const response = await axiosClient.get('/super-admin/overview');
    return response.data;
  },

  async listPlatformCompanies(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    );
    const response = await axiosClient.get('/super-admin/companies', { params });
    return response.data;
  },

  async createApprovedCompany(payload) {
    const response = await axiosClient.post('/super-admin/companies', payload);
    return response.data;
  },

  async reviewCompanyApproval(companyId, approvalStatus, note = '') {
    const response = await axiosClient.patch(`/super-admin/companies/${companyId}/approval`, {
      approvalStatus,
      note: note || null,
    });
    return response.data;
  },

  async updateCompanyStatus(companyId, active, note = '') {
    const response = await axiosClient.patch(`/super-admin/companies/${companyId}/status`, {
      active,
      note: note || null,
    });
    return response.data;
  },

  async listModeratedJobs(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    );
    const response = await axiosClient.get('/super-admin/jobs', { params });
    return response.data;
  },

  async moderateJob(jobId, moderationStatus, moderationNote = '') {
    const response = await axiosClient.patch(`/super-admin/jobs/${jobId}/moderate`, {
      moderationStatus,
      moderationNote: moderationNote || null,
    });
    return response.data;
  },

  // Company Admin endpoints
  async getCompanyAdminOverview() {
    const response = await axiosClient.get('/company-admin/overview');
    return response.data;
  },

  async getCompanyProfile() {
    const response = await axiosClient.get('/company-admin/profile');
    return response.data;
  },

  async updateCompanyProfile(payload) {
    const response = await axiosClient.put('/company-admin/profile', payload);
    return response.data;
  },

  async listCompanyRecruiters() {
    const response = await axiosClient.get('/company-admin/recruiters');
    return response.data;
  },

  async inviteCompanyRecruiter(payload) {
    const response = await axiosClient.post('/company-admin/recruiters', payload);
    return response.data;
  },

  async assignRecruiterToJob(jobId, recruiterId) {
    const response = await axiosClient.patch(`/company-admin/jobs/${jobId}/assign-recruiter`, {
      recruiterId,
    });
    return response.data;
  },

  // Company Admin Job Opening Management endpoints
  async getCompanyJobDashboard() {
    const response = await axiosClient.get('/company-admin/jobs/dashboard');
    return response.data;
  },

  async listCompanyJobs(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    );
    const response = await axiosClient.get('/company-admin/jobs', { params });
    return response.data;
  },

  async createCompanyJob(payload) {
    const response = await axiosClient.post('/company-admin/jobs', payload);
    return response.data;
  },

  async getCompanyJobDetails(jobId) {
    const response = await axiosClient.get(`/company-admin/jobs/${jobId}`);
    return response.data;
  },

  async previewCompanyJob(jobId) {
    const response = await axiosClient.get(`/company-admin/jobs/${jobId}/preview`);
    return response.data;
  },

  async getCompanyJobApplicationCount(jobId) {
    const response = await axiosClient.get(`/company-admin/jobs/${jobId}/applications-count`);
    return response.data;
  },

  async listCompanyJobApplications(jobId, filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    );
    const response = await axiosClient.get(`/company-admin/jobs/${jobId}/applications`, { params });
    return response.data;
  },

  async updateCompanyJob(jobId, payload) {
    const response = await axiosClient.put(`/company-admin/jobs/${jobId}`, payload);
    return response.data;
  },

  async publishCompanyJob(jobId) {
    const response = await axiosClient.patch(`/company-admin/jobs/${jobId}/publish`);
    return response.data;
  },

  async pauseCompanyJob(jobId) {
    const response = await axiosClient.patch(`/company-admin/jobs/${jobId}/pause`);
    return response.data;
  },

  async reopenCompanyJob(jobId) {
    const response = await axiosClient.patch(`/company-admin/jobs/${jobId}/reopen`);
    return response.data;
  },

  async closeCompanyJob(jobId) {
    const response = await axiosClient.patch(`/company-admin/jobs/${jobId}/close`);
    return response.data;
  },

  async deleteCompanyDraftJob(jobId) {
    const response = await axiosClient.delete(`/company-admin/jobs/${jobId}`);
    return response.data;
  },
};
