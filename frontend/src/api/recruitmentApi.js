import axiosClient from './axiosClient';

export const recruitmentApi = {
  // Public job discovery
  async listPublishedJobs(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined)
    );
    const response = await axiosClient.get('/jobs', { params });
    return response.data;
  },

  async getPublishedJob(jobId) {
    const response = await axiosClient.get(`/jobs/${jobId}`);
    return response.data;
  },

  // Recruiter & Admin job management
  async listManagedJobs(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined)
    );
    const response = await axiosClient.get('/manage/jobs', { params });
    return response.data;
  },

  async getManagedJob(jobId) {
    const response = await axiosClient.get(`/manage/jobs/${jobId}`);
    return response.data;
  },

  async getManagedTeamOptions() {
    const response = await axiosClient.get('/manage/jobs/team-options');
    return response.data;
  },

  async previewManagedJob(jobId) {
    const response = await axiosClient.get(`/manage/jobs/${jobId}/preview`);
    return response.data;
  },

  async createJob(payload) {
    const response = await axiosClient.post('/manage/jobs', payload);
    return response.data;
  },

  async updateJob(jobId, payload) {
    const response = await axiosClient.put(`/manage/jobs/${jobId}`, payload);
    return response.data;
  },

  async submitJobForApproval(jobId) {
    const response = await axiosClient.post(`/manage/jobs/${jobId}/submit-approval`);
    return response.data;
  },

  async publishJob(jobId) {
    const response = await axiosClient.post(`/manage/jobs/${jobId}/publish`);
    return response.data;
  },

  async pauseJob(jobId) {
    const response = await axiosClient.post(`/manage/jobs/${jobId}/pause`);
    return response.data;
  },

  async reopenJob(jobId) {
    const response = await axiosClient.post(`/manage/jobs/${jobId}/reopen`);
    return response.data;
  },

  async markJobFilled(jobId) {
    const response = await axiosClient.post(`/manage/jobs/${jobId}/fill`);
    return response.data;
  },

  async duplicateJob(jobId) {
    const response = await axiosClient.post(`/manage/jobs/${jobId}/duplicate`);
    return response.data;
  },

  async closeJob(jobId) {
    const response = await axiosClient.post(`/manage/jobs/${jobId}/close`);
    return response.data;
  },

  async archiveJob(jobId) {
    const response = await axiosClient.post(`/manage/jobs/${jobId}/archive`);
    return response.data;
  },

  // Candidate resumes
  async listResumes() {
    const response = await axiosClient.get('/candidate/resumes');
    return response.data;
  },

  async uploadResume(file, primary = true) {
    const formData = new FormData();
    formData.append('file', file);
    const response = await axiosClient.post(`/candidate/resumes?primary=${primary}`, formData);
    return response.data;
  },

  async replaceResume(resumeId, file) {
    const formData = new FormData();
    formData.append('file', file);
    const response = await axiosClient.post(`/candidate/resumes/${resumeId}/replace`, formData);
    return response.data;
  },

  async reparseResume(resumeId) {
    const response = await axiosClient.post(`/candidate/resumes/${resumeId}/parse`);
    return response.data;
  },

  async setPrimaryResume(resumeId) {
    const response = await axiosClient.patch(`/candidate/resumes/${resumeId}/primary`);
    return response.data;
  },

  async deleteResume(resumeId) {
    const response = await axiosClient.delete(`/candidate/resumes/${resumeId}`);
    return response.data;
  },

  async downloadResume(resumeId, fileName = 'resume.pdf') {
    const response = await axiosClient.get(`/resumes/${resumeId}/download`, {
      responseType: 'blob',
    });
    const blobUrl = window.URL.createObjectURL(new Blob([response.data], { type: 'application/pdf' }));
    const link = document.createElement('a');
    link.href = blobUrl;
    link.download = fileName;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(blobUrl);
  },

  async previewResumeBlobUrl(resumeId) {
    const response = await axiosClient.get(`/resumes/${resumeId}/download?inline=true`, {
      responseType: 'blob',
    });
    return window.URL.createObjectURL(new Blob([response.data], { type: 'application/pdf' }));
  },

  // Candidate applications & dashboard
  async getCandidateDashboard() {
    const response = await axiosClient.get('/candidate/dashboard');
    return response.data;
  },

  async applyToJob(payload) {
    const response = await axiosClient.post('/candidate/applications', payload);
    return response.data;
  },

  async listCandidateApplications() {
    const response = await axiosClient.get('/candidate/applications');
    return response.data;
  },

  async getCandidateApplication(applicationId) {
    const response = await axiosClient.get(`/candidate/applications/${applicationId}`);
    return response.data;
  },

  async withdrawApplication(applicationId) {
    const response = await axiosClient.post(`/candidate/applications/${applicationId}/withdraw`);
    return response.data;
  },

  // Candidate saved jobs
  async listSavedJobs() {
    const response = await axiosClient.get('/candidate/saved-jobs');
    return response.data;
  },

  async saveJob(jobId) {
    const response = await axiosClient.post(`/candidate/saved-jobs/${jobId}`);
    return response.data;
  },

  async removeSavedJob(jobId) {
    const response = await axiosClient.delete(`/candidate/saved-jobs/${jobId}`);
    return response.data;
  },

  // Candidate account settings
  async changeCandidatePassword(payload) {
    const response = await axiosClient.put('/candidate/account/password', payload);
    return response.data;
  },

  async getNotificationPreferences() {
    const response = await axiosClient.get('/candidate/account/preferences');
    return response.data;
  },

  async updateNotificationPreferences(payload) {
    const response = await axiosClient.put('/candidate/account/preferences', payload);
    return response.data;
  },

  // Candidate help & support
  async listSupportTickets() {
    const response = await axiosClient.get('/candidate/support');
    return response.data;
  },

  async createSupportTicket(payload) {
    const response = await axiosClient.post('/candidate/support', payload);
    return response.data;
  },

  // Pipeline & recruiter application review
  async getPipelineStages() {
    const response = await axiosClient.get('/pipeline/stages');
    return response.data;
  },

  async getEnabledInterviewTypes() {
    const response = await axiosClient.get('/pipeline/interview-types');
    return response.data;
  },

  async listManagedApplications(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined)
    );
    const response = await axiosClient.get('/manage/applications', { params });
    return response.data;
  },

  async listJobApplications(jobId, filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined)
    );
    const response = await axiosClient.get(`/manage/jobs/${jobId}/applications`, { params });
    return response.data;
  },

  async updateApplicationStage(applicationId, payload) {
    const response = await axiosClient.patch(`/manage/applications/${applicationId}/stage`, payload);
    return response.data;
  },

  async retryApplicationStatusEmail(applicationId) {
    const response = await axiosClient.post(`/manage/applications/${applicationId}/retry-status-email`);
    return response.data;
  },

  async addInternalNote(applicationId, content) {
    const response = await axiosClient.post(`/manage/applications/${applicationId}/notes`, { content });
    return response.data;
  },

  async recalculateMatch(applicationId) {
    const response = await axiosClient.post(`/manage/applications/${applicationId}/recalculate-match`);
    return response.data;
  },

  // Recruiter & Admin analytics
  async getAnalytics(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined)
    );
    const response = await axiosClient.get('/manage/analytics', { params });
    return response.data;
  },

  async getOperationalReport(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined)
    );
    const response = await axiosClient.get('/manage/reports/operational', { params });
    return response.data;
  },

  // In-app notifications
  async getNotifications(unreadOnly = false) {
    const response = await axiosClient.get('/notifications', { params: { unreadOnly } });
    return response.data;
  },

  async markNotificationRead(notificationId) {
    const response = await axiosClient.patch(`/notifications/${notificationId}/read`);
    return response.data;
  },

  async markAllNotificationsRead() {
    const response = await axiosClient.patch('/notifications/read-all');
    return response.data;
  },

  // Interviews & feedback (Phase 5)
  async listSelectableInterviewers() {
    const response = await axiosClient.get('/manage/interviewers');
    return response.data;
  },

  async listManagedInterviews() {
    const response = await axiosClient.get('/manage/interviews');
    return response.data;
  },

  async listApplicationInterviews(applicationId) {
    const response = await axiosClient.get(`/manage/applications/${applicationId}/interviews`);
    return response.data;
  },

  async scheduleInterview(payload) {
    const response = await axiosClient.post('/manage/interviews', payload);
    return response.data;
  },

  async rescheduleInterview(interviewId, payload) {
    const response = await axiosClient.put(`/manage/interviews/${interviewId}/reschedule`, payload);
    return response.data;
  },

  async cancelInterview(interviewId, reason = '') {
    const response = await axiosClient.post(`/manage/interviews/${interviewId}/cancel`, { reason });
    return response.data;
  },

  async completeInterview(interviewId) {
    const response = await axiosClient.post(`/manage/interviews/${interviewId}/complete`);
    return response.data;
  },

  async listCandidateInterviews() {
    const response = await axiosClient.get('/candidate/interviews');
    return response.data;
  },

  async getInterviewerDashboard() {
    const response = await axiosClient.get('/interviews/dashboard');
    return response.data;
  },

  async listAssignedInterviews(filters = {}) {
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value !== '' && value !== null && value !== undefined)
    );
    const response = await axiosClient.get('/interviews/assigned', { params });
    return response.data;
  },

  async getInterviewDetail(interviewId) {
    const response = await axiosClient.get(`/interviews/${interviewId}`);
    return response.data;
  },

  async updateAssignedInterviewStatus(interviewId, payload) {
    const response = await axiosClient.patch(`/interviews/${interviewId}/status`, payload);
    return response.data;
  },

  async submitInterviewFeedback(interviewId, payload) {
    const response = await axiosClient.put(`/interviews/${interviewId}/feedback`, payload);
    return response.data;
  },

  // Hiring decisions (Phase 6)
  async listHiringDecisions(applicationId) {
    const response = await axiosClient.get(`/manage/applications/${applicationId}/decisions`);
    return response.data;
  },

  async recordHiringDecision(applicationId, payload) {
    const response = await axiosClient.post(`/manage/applications/${applicationId}/decision`, payload);
    return response.data;
  },

  // Offer management (Phase 6)
  async listManagedOffers() {
    const response = await axiosClient.get('/manage/offers');
    return response.data;
  },

  async listApplicationOffers(applicationId) {
    const response = await axiosClient.get(`/manage/applications/${applicationId}/offers`);
    return response.data;
  },

  async getManagedOffer(offerId) {
    const response = await axiosClient.get(`/manage/offers/${offerId}`);
    return response.data;
  },

  async createOffer(payload) {
    const response = await axiosClient.post('/manage/offers', payload);
    return response.data;
  },

  async updateDraftOffer(offerId, payload) {
    const response = await axiosClient.put(`/manage/offers/${offerId}`, payload);
    return response.data;
  },

  async sendOffer(offerId, note = '') {
    const response = await axiosClient.post(`/manage/offers/${offerId}/send`, { note });
    return response.data;
  },

  async withdrawOffer(offerId, note = '') {
    const response = await axiosClient.post(`/manage/offers/${offerId}/withdraw`, { note });
    return response.data;
  },

  async expireOffer(offerId, note = '') {
    const response = await axiosClient.post(`/manage/offers/${offerId}/expire`, { note });
    return response.data;
  },

  async listCandidateOffers() {
    const response = await axiosClient.get('/candidate/offers');
    return response.data;
  },

  async getCandidateOffer(offerId) {
    const response = await axiosClient.get(`/candidate/offers/${offerId}`);
    return response.data;
  },

  async acceptOffer(offerId, note = '') {
    const response = await axiosClient.post(`/candidate/offers/${offerId}/accept`, { note });
    return response.data;
  },

  async declineOffer(offerId, note = '') {
    const response = await axiosClient.post(`/candidate/offers/${offerId}/decline`, { note });
    return response.data;
  },

  // Onboarding handoff & checklist tasks (Phase 6)
  async listOnboardingStaffOptions() {
    const response = await axiosClient.get('/manage/onboarding/staff-options');
    return response.data;
  },

  async listManagedOnboarding() {
    const response = await axiosClient.get('/manage/onboarding');
    return response.data;
  },

  async getManagedOnboarding(handoffId) {
    const response = await axiosClient.get(`/manage/onboarding/${handoffId}`);
    return response.data;
  },

  async updateOnboardingHandoff(handoffId, payload) {
    const response = await axiosClient.put(`/manage/onboarding/${handoffId}`, payload);
    return response.data;
  },

  async addOnboardingTask(handoffId, payload) {
    const response = await axiosClient.post(`/manage/onboarding/${handoffId}/tasks`, payload);
    return response.data;
  },

  async updateOnboardingTask(handoffId, taskId, payload) {
    const response = await axiosClient.patch(`/manage/onboarding/${handoffId}/tasks/${taskId}`, payload);
    return response.data;
  },

  async listCandidateOnboarding() {
    const response = await axiosClient.get('/candidate/onboarding');
    return response.data;
  },

  async updateCandidateOnboardingTask(handoffId, taskId, status) {
    const response = await axiosClient.patch(`/candidate/onboarding/${handoffId}/tasks/${taskId}`, {
      status,
    });
    return response.data;
  },

  async getCompanyTeamAccess() {
    const response = await axiosClient.get('/company-admin/team');
    return response.data;
  },

  async inviteCompanyMember(payload) {
    const response = await axiosClient.post('/company-admin/team/invitations', payload);
    return response.data;
  },

  async resendCompanyInvitation(invitationId) {
    const response = await axiosClient.post(`/company-admin/team/invitations/${invitationId}/resend`);
    return response.data;
  },

  async revokeCompanyInvitation(invitationId) {
    const response = await axiosClient.post(`/company-admin/team/invitations/${invitationId}/revoke`);
    return response.data;
  },

  async updateCompanyMemberRole(userId, role) {
    const response = await axiosClient.patch(`/company-admin/team/members/${userId}/role`, { role });
    return response.data;
  },

  async updateCompanyMemberStatus(userId, active) {
    const response = await axiosClient.patch(`/company-admin/team/members/${userId}/status`, { active });
    return response.data;
  },

  async getInvitationDetails(token) {
    const response = await axiosClient.get(`/auth/invitations/${encodeURIComponent(token)}`);
    return response.data;
  },

  async acceptInvitation(token, payload) {
    const response = await axiosClient.post(`/auth/invitations/${encodeURIComponent(token)}/accept`, payload);
    return response.data;
  },

  async listPendingApprovalJobs() {
    const response = await axiosClient.get('/company-admin/jobs/pending-approval');
    return response.data;
  },

  async approveAndPublishCompanyJob(jobId, comment = '') {
    const response = await axiosClient.post(`/company-admin/jobs/${jobId}/approve`, { comment });
    return response.data;
  },

  async requestCompanyJobChanges(jobId, comment) {
    const response = await axiosClient.post(`/company-admin/jobs/${jobId}/request-changes`, { comment });
    return response.data;
  },

  async exportCompanyAnalytics({ format = 'csv', jobId, fromDate, toDate } = {}) {
    const params = { format };
    if (jobId) params.jobId = jobId;
    if (fromDate) params.fromDate = fromDate;
    if (toDate) params.toDate = toDate;
    const response = await axiosClient.get('/company-admin/reports/export', {
      params,
      responseType: 'blob',
    });
    const disposition = response.headers?.['content-disposition'] || '';
    const match = disposition.match(/filename="?([^"]+)"?/i);
    const today = new Date().toISOString().slice(0, 10);
    const filename = match?.[1] || `company-analytics-${today}.${format === 'xlsx' ? 'xlsx' : 'csv'}`;
    return { blob: response.data, filename };
  },

  async exportPlatformAnalytics({ format = 'csv', scope = 'filtered', jobId, fromDate, toDate } = {}) {
    const params = { format, scope };
    if (scope !== 'all') {
      if (jobId) params.jobId = jobId;
      if (fromDate) params.fromDate = fromDate;
      if (toDate) params.toDate = toDate;
    }
    const response = await axiosClient.get('/super-admin/reports/export', {
      params,
      responseType: 'blob',
    });
    const disposition = response.headers?.['content-disposition'] || '';
    const match = disposition.match(/filename="?([^"]+)"?/i);
    const today = new Date().toISOString().slice(0, 10);
    const ext = format === 'xlsx' ? 'xlsx' : format === 'pdf' ? 'pdf' : 'csv';
    const filename = match?.[1] || `talentpulse-platform-analytics-${scope}-${today}.${ext}`;
    return { blob: response.data, filename };
  },
};
