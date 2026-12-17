import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import GuestRoute from './components/auth/GuestRoute';
import ProtectedRoute from './components/auth/ProtectedRoute';
import { AuthProvider } from './context/AuthContext';
import AdminAuditLogsPage from './pages/admin/AdminAuditLogsPage';
import AdminDashboard from './pages/admin/AdminDashboard';
import AdminSettingsPage from './pages/admin/AdminSettingsPage';
import SuperAdminDashboard from './pages/admin/SuperAdminDashboard';
import CompanyAdminDashboard from './pages/company/CompanyAdminDashboard';
import CompanyCreateJobPage from './pages/company/CompanyCreateJobPage';
import CompanyEditJobPage from './pages/company/CompanyEditJobPage';
import CompanyJobDetailPage from './pages/company/CompanyJobDetailPage';
import CompanyJobPreviewPage from './pages/company/CompanyJobPreviewPage';
import CompanyJobsDashboardPage from './pages/company/CompanyJobsDashboardPage';
import CompanyTeamAccessPage from './pages/company/CompanyTeamAccessPage';
import AcceptInvitationPage from './pages/public/AcceptInvitationPage';
import CandidateAccountSettingsPage from './pages/candidate/CandidateAccountSettingsPage';
import CandidateApplicationsPage from './pages/candidate/CandidateApplicationsPage';
import CandidateDashboard from './pages/candidate/CandidateDashboard';
import CandidateInterviewsPage from './pages/candidate/CandidateInterviewsPage';
import CandidateJobApplyPage from './pages/candidate/CandidateJobApplyPage';
import CandidateProfilePage from './pages/candidate/CandidateProfilePage';
import CandidateSavedJobsPage from './pages/candidate/CandidateSavedJobsPage';
import CandidateSupportPage from './pages/candidate/CandidateSupportPage';
import NotificationsPage from './pages/common/NotificationsPage';
import InterviewerDashboard from './pages/interviewer/InterviewerDashboard';
import InterviewerEvaluationPage from './pages/interviewer/InterviewerEvaluationPage';
import InterviewerInterviewDetailPage from './pages/interviewer/InterviewerInterviewDetailPage';
import InterviewerInterviewsPage from './pages/interviewer/InterviewerInterviewsPage';
import InterviewerProfilePage from './pages/interviewer/InterviewerProfilePage';
import ManageApplicationsInboxPage from './pages/manage/ManageApplicationsInboxPage';
import ManageApplicationsPage from './pages/manage/ManageApplicationsPage';
import ManageInterviewsPage from './pages/manage/ManageInterviewsPage';
import ManageJobsPage from './pages/manage/ManageJobsPage';
import ManageOffersPage from './pages/manage/ManageOffersPage';
import ManageOnboardingPage from './pages/manage/ManageOnboardingPage';
import OperationalReportsPage from './pages/manage/OperationalReportsPage';
import CompanyRegisterPage from './pages/public/CompanyRegisterPage';
import HomePage from './pages/public/HomePage';
import JobDetailPage from './pages/public/JobDetailPage';
import JobsPage from './pages/public/JobsPage';
import LoginPage from './pages/public/LoginPage';
import RegisterPage from './pages/public/RegisterPage';
import UnauthorizedPage from './pages/public/UnauthorizedPage';
import RecruiterDashboard from './pages/recruiter/RecruiterDashboard';
import RecruiterProfilePage from './pages/recruiter/RecruiterProfilePage';

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/jobs" element={<JobsPage />} />
          <Route path="/jobs/:id" element={<JobDetailPage />} />
          <Route
            path="/jobs/:id/apply"
            element={
              <ProtectedRoute allowedRoles={['CANDIDATE']}>
                <CandidateJobApplyPage />
              </ProtectedRoute>
            }
          />
          <Route path="/company-registration" element={<CompanyRegisterPage />} />
          <Route path="/accept-invitation" element={<AcceptInvitationPage />} />
          <Route
            path="/login"
            element={
              <GuestRoute>
                <LoginPage />
              </GuestRoute>
            }
          />
          <Route
            path="/register"
            element={
              <GuestRoute>
                <RegisterPage />
              </GuestRoute>
            }
          />
          <Route path="/unauthorized" element={<UnauthorizedPage />} />

          <Route
            path="/candidate/dashboard"
            element={
              <ProtectedRoute allowedRoles={['CANDIDATE']}>
                <CandidateDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/candidate/profile"
            element={
              <ProtectedRoute allowedRoles={['CANDIDATE']}>
                <CandidateProfilePage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/candidate/applications"
            element={
              <ProtectedRoute allowedRoles={['CANDIDATE']}>
                <CandidateApplicationsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/candidate/interviews"
            element={
              <ProtectedRoute allowedRoles={['CANDIDATE']}>
                <CandidateInterviewsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/candidate/resumes"
            element={<Navigate to="/candidate/profile#resume" replace />}
          />
          <Route
            path="/candidate/saved-jobs"
            element={
              <ProtectedRoute allowedRoles={['CANDIDATE']}>
                <CandidateSavedJobsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/candidate/settings"
            element={
              <ProtectedRoute allowedRoles={['CANDIDATE']}>
                <CandidateAccountSettingsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/candidate/support"
            element={
              <ProtectedRoute allowedRoles={['CANDIDATE']}>
                <CandidateSupportPage />
              </ProtectedRoute>
            }
          />

          <Route
            path="/recruiter/dashboard"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER']}>
                <RecruiterDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/recruiter/profile"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER']}>
                <RecruiterProfilePage />
              </ProtectedRoute>
            }
          />

          <Route
            path="/company/dashboard"
            element={
              <ProtectedRoute allowedRoles={['COMPANY_ADMIN']}>
                <CompanyAdminDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/company/team"
            element={
              <ProtectedRoute allowedRoles={['COMPANY_ADMIN']}>
                <CompanyTeamAccessPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/company/jobs"
            element={
              <ProtectedRoute allowedRoles={['COMPANY_ADMIN']}>
                <CompanyJobsDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/company/jobs/new"
            element={
              <ProtectedRoute allowedRoles={['COMPANY_ADMIN']}>
                <CompanyCreateJobPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/company/jobs/:id"
            element={
              <ProtectedRoute allowedRoles={['COMPANY_ADMIN']}>
                <CompanyJobDetailPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/company/jobs/:id/edit"
            element={
              <ProtectedRoute allowedRoles={['COMPANY_ADMIN']}>
                <CompanyEditJobPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/company/jobs/:id/preview"
            element={
              <ProtectedRoute allowedRoles={['COMPANY_ADMIN']}>
                <CompanyJobPreviewPage />
              </ProtectedRoute>
            }
          />
          <Route path="/company-admin/dashboard" element={<Navigate to="/company/dashboard" replace />} />

          <Route
            path="/manage/jobs"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}>
                <ManageJobsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/manage/applications"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}>
                <ManageApplicationsInboxPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/manage/jobs/:jobId/applications"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}>
                <ManageApplicationsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/manage/interviews"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}>
                <ManageInterviewsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/manage/offers"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}>
                <ManageOffersPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/manage/onboarding"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}>
                <ManageOnboardingPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/manage/reports"
            element={
              <ProtectedRoute allowedRoles={['RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}>
                <OperationalReportsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/interviewer/dashboard"
            element={
              <ProtectedRoute allowedRoles={['INTERVIEWER']}>
                <InterviewerDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/interviewer/interviews"
            element={
              <ProtectedRoute
                allowedRoles={['INTERVIEWER', 'RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}
              >
                <InterviewerInterviewsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/interviewer/interviews/:id"
            element={
              <ProtectedRoute
                allowedRoles={['INTERVIEWER', 'RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN']}
              >
                <InterviewerInterviewDetailPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/interviewer/interviews/:id/evaluate"
            element={
              <ProtectedRoute allowedRoles={['INTERVIEWER']}>
                <InterviewerEvaluationPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/interviewer/profile"
            element={
              <ProtectedRoute allowedRoles={['INTERVIEWER']}>
                <InterviewerProfilePage />
              </ProtectedRoute>
            }
          />

          <Route
            path="/admin/dashboard"
            element={
              <ProtectedRoute allowedRoles={['SUPER_ADMIN', 'ADMIN']}>
                <SuperAdminDashboard />
              </ProtectedRoute>
            }
          />
          <Route path="/super-admin/dashboard" element={<Navigate to="/admin/dashboard" replace />} />
          <Route
            path="/admin/users"
            element={
              <ProtectedRoute allowedRoles={['SUPER_ADMIN', 'ADMIN']}>
                <AdminDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/settings"
            element={
              <ProtectedRoute allowedRoles={['SUPER_ADMIN', 'ADMIN']}>
                <AdminSettingsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/admin/audit-logs"
            element={
              <ProtectedRoute allowedRoles={['SUPER_ADMIN', 'ADMIN']}>
                <AdminAuditLogsPage />
              </ProtectedRoute>
            }
          />
          <Route
            path="/notifications"
            element={
              <ProtectedRoute>
                <NotificationsPage />
              </ProtectedRoute>
            }
          />

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
