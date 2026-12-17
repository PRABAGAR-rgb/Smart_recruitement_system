import {
  AlertCircle,
  CheckCircle2,
  Download,
  Eye,
  FileText,
  Loader2,
  Plus,
  RefreshCw,
  Save,
  Sparkles,
  Star,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { profileApi } from '../../api/profileApi';
import { recruitmentApi } from '../../api/recruitmentApi';
import ResumePreviewModal from '../../components/candidate/ResumePreviewModal';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import ProfileAvatarEditor from '../../components/common/ProfileAvatarEditor';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { saveAuthSession } from '../../utils/authStorage';
import { formatDateTime, formatFileSize } from '../../utils/formatters';

const MAX_PDF_BYTES = 5 * 1024 * 1024;

function getParseBadge(status) {
  switch (status) {
    case 'PARSED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'PARTIAL':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    case 'FAILED':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    default:
      return 'bg-slate-100 text-slate-600 border-slate-200';
  }
}

function validatePdfSelection(file) {
  if (!file) return 'Please select a PDF file.';
  const isPdfType = file.type === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf');
  if (!isPdfType) return 'Only PDF files (.pdf) are allowed.';
  if (file.size === 0) return 'Selected PDF file is empty.';
  if (file.size > MAX_PDF_BYTES) return 'Resume file size must not exceed 5 MB.';
  return null;
}

export default function CandidateProfilePage() {
  const location = useLocation();
  const navigate = useNavigate();
  const { user, refreshUser, updateProfilePicture, logout } = useAuth();
  const isCandidateRole = user?.role === 'CANDIDATE';
  const [form, setForm] = useState({
    fullName: '',
    phone: '',
    location: '',
    headline: '',
    summary: '',
    yearsOfExperience: 0,
    education: '',
    certifications: '',
    linkedinUrl: '',
    portfolioUrl: '',
  });
  const [skills, setSkills] = useState([]);
  const [newSkill, setNewSkill] = useState('');
  const [email, setEmail] = useState('');
  const [profilePicture, setProfilePicture] = useState('');
  const [resumes, setResumes] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [busyResumeId, setBusyResumeId] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [resumeMsg, setResumeMsg] = useState({ error: '', success: '' });
  const [previewTarget, setPreviewTarget] = useState(null);

  const [emailChangeStatus, setEmailChangeStatus] = useState(null);
  const [editingEmail, setEditingEmail] = useState(false);
  const [newEmailInput, setNewEmailInput] = useState('');
  const [verificationCode, setVerificationCode] = useState('');
  const [emailBusy, setEmailBusy] = useState(false);
  const [emailFeedback, setEmailFeedback] = useState({ error: '', success: '' });

  const [deletionStatus, setDeletionStatus] = useState(null);
  const [showDeletePanel, setShowDeletePanel] = useState(false);
  const [deletePassword, setDeletePassword] = useState('');
  const [deleteConfirmText, setDeleteConfirmText] = useState('');
  const [deleteCode, setDeleteCode] = useState('');
  const [deleteBusy, setDeleteBusy] = useState(false);
  const [deleteFeedback, setDeleteFeedback] = useState({ error: '', success: '' });

  const applyProfileData = useCallback(
    (data) => {
      if (!data) return;
      setEmail(data.email || '');
      const nextPic = data.profilePicture || '';
      setProfilePicture(nextPic);
      updateProfilePicture(nextPic);
      setForm({
        fullName: data.fullName || '',
        phone: data.phone || '',
        location: data.location || '',
        headline: data.headline || '',
        summary: data.summary || '',
        yearsOfExperience: data.yearsOfExperience ?? 0,
        education: data.education || '',
        certifications: data.certifications || '',
        linkedinUrl: data.linkedinUrl || '',
        portfolioUrl: data.portfolioUrl || '',
      });
      setSkills(data.skills || []);
    },
    [updateProfilePicture]
  );

  const refreshProfileAndResumes = useCallback(async () => {
    const [profileRes, resumesRes] = await Promise.all([
      profileApi.getCandidateProfile(),
      recruitmentApi.listResumes(),
    ]);
    applyProfileData(profileRes?.data);
    setResumes(resumesRes?.data || []);
  }, []);

  useEffect(() => {
    let active = true;
    async function load() {
      try {
        const [profileRes, resumesRes, emailChangeRes, deletionRes] = await Promise.all([
          profileApi.getCandidateProfile(),
          recruitmentApi.listResumes(),
          profileApi.getCandidateEmailChangeStatus().catch(() => null),
          profileApi.getCandidateDeleteAccountStatus().catch(() => null),
        ]);
        if (active) {
          applyProfileData(profileRes?.data);
          setResumes(resumesRes?.data || []);
          setEmailChangeStatus(emailChangeRes?.data || null);
          setDeletionStatus(deletionRes?.data || null);
        }
      } catch (err) {
        if (active) {
          setError(extractApiError(err, 'Unable to load candidate profile.').message);
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, []);

  const handleChange = (field) => (e) => {
    const value = field === 'yearsOfExperience' ? Number(e.target.value || 0) : e.target.value;
    setForm((prev) => ({ ...prev, [field]: value }));
  };

  const handleRequestEmailChange = async (e) => {
    e.preventDefault();
    const trimmed = newEmailInput.trim();
    if (!trimmed || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmed)) {
      setEmailFeedback({ error: 'Please enter a valid email address.', success: '' });
      return;
    }
    setEmailBusy(true);
    setEmailFeedback({ error: '', success: '' });
    try {
      const res = await profileApi.requestCandidateEmailChange(trimmed);
      setEmailChangeStatus(res?.data || null);
      setEditingEmail(false);
      setNewEmailInput('');
      setVerificationCode('');
      setEmailFeedback({
        error: '',
        success: `Verification code sent to ${res?.data?.pendingNewEmail || trimmed}. Your current email remains active until verified.`,
      });
    } catch (err) {
      setEmailFeedback({
        error: extractApiError(err, 'Unable to request email change.').message,
        success: '',
      });
    } finally {
      setEmailBusy(false);
    }
  };

  const handleResendEmailCode = async () => {
    setEmailBusy(true);
    setEmailFeedback({ error: '', success: '' });
    try {
      const res = await profileApi.resendCandidateEmailChange();
      setEmailChangeStatus(res?.data || null);
      setEmailFeedback({
        error: '',
        success: `A fresh verification code was sent to ${res?.data?.pendingNewEmail}.`,
      });
    } catch (err) {
      setEmailFeedback({
        error: extractApiError(err, 'Unable to resend verification code.').message,
        success: '',
      });
    } finally {
      setEmailBusy(false);
    }
  };

  const handleCancelEmailChange = async () => {
    setEmailBusy(true);
    setEmailFeedback({ error: '', success: '' });
    try {
      const res = await profileApi.cancelCandidateEmailChange();
      setEmailChangeStatus(res?.data || null);
      setVerificationCode('');
      setEmailFeedback({ error: '', success: 'Pending email change cancelled.' });
    } catch (err) {
      setEmailFeedback({
        error: extractApiError(err, 'Unable to cancel pending email change.').message,
        success: '',
      });
    } finally {
      setEmailBusy(false);
    }
  };

  const handleVerifyEmailChange = async (e) => {
    e.preventDefault();
    if (!verificationCode.trim()) {
      setEmailFeedback({ error: 'Please enter the 6-digit verification code.', success: '' });
      return;
    }
    setEmailBusy(true);
    setEmailFeedback({ error: '', success: '' });
    try {
      const res = await profileApi.verifyCandidateEmailChange(verificationCode.trim());
      if (res?.data?.accessToken && res?.data?.user) {
        saveAuthSession(res.data.accessToken, res.data.user);
        setEmail(res.data.user.email || '');
        await refreshUser();
      }
      setEmailChangeStatus(null);
      setVerificationCode('');
      setEmailFeedback({
        error: '',
        success: 'Your account email has been verified and updated.',
      });
    } catch (err) {
      setEmailFeedback({
        error: extractApiError(err, 'Unable to verify email code.').message,
        success: '',
      });
    } finally {
      setEmailBusy(false);
    }
  };

  const handleAddSkill = () => {
    const trimmed = newSkill.trim();
    if (!trimmed) return;
    const exists = skills.some((s) => s.name.toLowerCase() === trimmed.toLowerCase());
    if (!exists) {
      setSkills((prev) => [...prev, { name: trimmed, source: 'MANUAL' }]);
    }
    setNewSkill('');
  };

  const handleRemoveSkill = (skillName) => {
    setSkills((prev) => prev.filter((s) => s.name !== skillName));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');

    if (!form.fullName.trim() || form.fullName.trim().length < 2) {
      setError('Full name must be at least 2 characters.');
      return;
    }

    setSaving(true);
    try {
      const res = await profileApi.updateCandidateProfile({
        ...form,
        skills: skills.map((s) => s.name),
      });
      applyProfileData(res?.data);
      await refreshUser();
      setSuccess('Your candidate profile, qualifications, and skills have been saved.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to update candidate profile.').message);
    } finally {
      setSaving(false);
    }
  };

  useEffect(() => {
    if (!loading && location.hash === '#resume') {
      const el = document.getElementById('resume');
      if (el) {
        el.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }
    }
  }, [loading, location.hash]);

  const handleUploadResume = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    const validationError = validatePdfSelection(file);
    if (validationError) {
      setResumeMsg({ error: validationError, success: '' });
      return;
    }
    setResumeMsg({ error: '', success: '' });
    setUploading(true);
    try {
      await recruitmentApi.uploadResume(file, resumes.length === 0);
      await refreshProfileAndResumes();
      setResumeMsg({ error: '', success: 'Resume uploaded and scanned cleanly.' });
    } catch (err) {
      setResumeMsg({
        error: extractApiError(err, 'Failed to upload resume.').message,
        success: '',
      });
    } finally {
      setUploading(false);
    }
  };

  const handleReplaceResume = async (resumeId, e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    const validationError = validatePdfSelection(file);
    if (validationError) {
      setResumeMsg({ error: validationError, success: '' });
      return;
    }
    setResumeMsg({ error: '', success: '' });
    setBusyResumeId(resumeId);
    try {
      await recruitmentApi.replaceResume(resumeId, file);
      await refreshProfileAndResumes();
      setResumeMsg({ error: '', success: 'Resume replaced successfully.' });
    } catch (err) {
      setResumeMsg({
        error: extractApiError(err, 'Failed to replace resume.').message,
        success: '',
      });
    } finally {
      setBusyResumeId(null);
    }
  };

  const handleReparseResume = async (resumeId) => {
    setResumeMsg({ error: '', success: '' });
    setBusyResumeId(resumeId);
    try {
      await recruitmentApi.reparseResume(resumeId);
      await refreshProfileAndResumes();
      setResumeMsg({ error: '', success: 'Resume details refreshed from PDF.' });
    } catch (err) {
      setResumeMsg({
        error: extractApiError(err, 'Unable to re-scan resume.').message,
        success: '',
      });
    } finally {
      setBusyResumeId(null);
    }
  };

  const handleSetPrimary = async (resumeId) => {
    setResumeMsg({ error: '', success: '' });
    setBusyResumeId(resumeId);
    try {
      await recruitmentApi.setPrimaryResume(resumeId);
      await refreshProfileAndResumes();
      setResumeMsg({ error: '', success: 'Primary resume updated.' });
    } catch (err) {
      setResumeMsg({
        error: extractApiError(err, 'Unable to update primary resume.').message,
        success: '',
      });
    } finally {
      setBusyResumeId(null);
    }
  };

  const handleDeleteResume = async (resume) => {
    if (!window.confirm(`Remove "${resume.fileName}"? This cannot be undone.`)) {
      return;
    }
    setResumeMsg({ error: '', success: '' });
    setBusyResumeId(resume.id);
    try {
      await recruitmentApi.deleteResume(resume.id);
      await refreshProfileAndResumes();
      setResumeMsg({ error: '', success: 'Resume removed.' });
    } catch (err) {
      setResumeMsg({
        error: extractApiError(err, 'Unable to remove resume.').message,
        success: '',
      });
    } finally {
      setBusyResumeId(null);
    }
  };

  const handleDownloadResume = async (resume) => {
    setResumeMsg({ error: '', success: '' });
    try {
      await recruitmentApi.downloadResume(resume.id, resume.fileName);
    } catch (err) {
      setResumeMsg({
        error: extractApiError(err, 'Unable to download resume.').message,
        success: '',
      });
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-4xl flex-1 space-y-8 px-4 py-10 sm:px-6 lg:px-8">
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Candidate Profile</h1>
          <div className="mt-1 flex flex-wrap items-center gap-3 text-sm text-slate-600">
            <p>
              Account email: <span className="font-medium text-slate-800">{email || '—'}</span>
            </p>
            {!loading && !editingEmail && !emailChangeStatus?.hasPending && (
              <button
                type="button"
                onClick={() => {
                  setEditingEmail(true);
                  setEmailFeedback({ error: '', success: '' });
                }}
                className="rounded-lg border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
              >
                Edit email
              </button>
            )}
          </div>

          {emailFeedback.error && (
            <div className="mt-4 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-xs text-rose-700">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{emailFeedback.error}</span>
            </div>
          )}

          {emailFeedback.success && (
            <div className="mt-4 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-xs text-emerald-700">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{emailFeedback.success}</span>
            </div>
          )}

          {editingEmail && !emailChangeStatus?.hasPending && (
            <form
              onSubmit={handleRequestEmailChange}
              className="mt-4 space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-4"
            >
              <p className="text-xs font-semibold uppercase tracking-wide text-slate-600">
                Request Account Email Update
              </p>
              <div className="flex flex-wrap gap-2">
                <input
                  type="email"
                  required
                  value={newEmailInput}
                  onChange={(e) => setNewEmailInput(e.target.value)}
                  placeholder="Enter new email address"
                  className="min-w-[240px] flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                />
                <button
                  type="submit"
                  disabled={emailBusy}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  {emailBusy && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                  Send Verification Code
                </button>
                <button
                  type="button"
                  disabled={emailBusy}
                  onClick={() => {
                    setEditingEmail(false);
                    setNewEmailInput('');
                  }}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                >
                  Cancel
                </button>
              </div>
            </form>
          )}

          {emailChangeStatus?.hasPending && (
            <div className="mt-4 space-y-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-900">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <span className="font-semibold">Pending Email Verification:</span>{' '}
                  <span className="font-medium">{emailChangeStatus.pendingNewEmail}</span>
                  {emailChangeStatus.expiresAt && (
                    <span className="ml-2 text-amber-700">
                      (Expires {formatDateTime(emailChangeStatus.expiresAt)})
                    </span>
                  )}
                </div>
                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={emailBusy}
                    onClick={handleResendEmailCode}
                    className="rounded-lg border border-amber-300 bg-white px-2.5 py-1 font-semibold text-amber-900 hover:bg-amber-100 disabled:opacity-60"
                  >
                    Resend Code
                  </button>
                  <button
                    type="button"
                    disabled={emailBusy}
                    onClick={handleCancelEmailChange}
                    className="rounded-lg border border-rose-200 bg-white px-2.5 py-1 font-semibold text-rose-700 hover:bg-rose-50 disabled:opacity-60"
                  >
                    Cancel Change
                  </button>
                </div>
              </div>
              <form onSubmit={handleVerifyEmailChange} className="flex flex-wrap items-center gap-2">
                <input
                  type="text"
                  required
                  value={verificationCode}
                  onChange={(e) => setVerificationCode(e.target.value)}
                  placeholder="Enter 6-digit verification code"
                  className="w-56 rounded-xl border border-amber-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none"
                />
                <button
                  type="submit"
                  disabled={emailBusy}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  {emailBusy && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                  Verify &amp; Update Email
                </button>
              </form>
            </div>
          )}

          {loading ? (
            <div className="mt-8 flex items-center gap-2 text-sm text-slate-500">
              <Loader2 className="h-4 w-4 animate-spin text-indigo-600" />
              <span>Loading profile...</span>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="mt-6 space-y-5">
              {error && (
                <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{error}</span>
                </div>
              )}

              {success && (
                <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{success}</span>
                </div>
              )}

              {/* Centered Editable Profile Picture above Full Name */}
              <ProfileAvatarEditor
                fullName={form.fullName}
                profilePicture={profilePicture}
                onUpload={(file) => profileApi.uploadCandidateProfilePicture(file)}
                onRemove={() => profileApi.deleteCandidateProfilePicture()}
                onProfileUpdated={applyProfileData}
              />

              <div className="grid gap-5 sm:grid-cols-2">
                <div>
                  <label className="block text-sm font-medium text-slate-700">Full Name</label>
                  <input
                    type="text"
                    required
                    value={form.fullName}
                    onChange={handleChange('fullName')}
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Phone</label>
                  <input
                    type="text"
                    value={form.phone}
                    onChange={handleChange('phone')}
                    placeholder="+1 555 0100"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Location</label>
                  <input
                    type="text"
                    value={form.location}
                    onChange={handleChange('location')}
                    placeholder="Bengaluru, India"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">
                    Years of Experience
                  </label>
                  <input
                    type="number"
                    min="0"
                    max="70"
                    value={form.yearsOfExperience}
                    onChange={handleChange('yearsOfExperience')}
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700">
                  Professional Headline
                </label>
                <input
                  type="text"
                  value={form.headline}
                  onChange={handleChange('headline')}
                  placeholder="Full-Stack Java & React Engineer"
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                />
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700">Summary</label>
                <textarea
                  rows={3}
                  value={form.summary}
                  onChange={handleChange('summary')}
                  placeholder="Briefly summarize your skills, experience, and career goals..."
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                />
              </div>

              {/* Skills editor (shows parsed vs manual and lets candidate correct) */}
              <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <label className="block text-sm font-semibold text-slate-800">
                      Skills &amp; Competencies
                    </label>
                    <p className="text-xs text-slate-500">
                      Resume-detected skills appear automatically. Add or remove skills to correct
                      your profile before saving.
                    </p>
                  </div>
                </div>

                <div className="mt-3 flex gap-2">
                  <input
                    type="text"
                    value={newSkill}
                    onChange={(e) => setNewSkill(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault();
                        handleAddSkill();
                      }
                    }}
                    placeholder="Add a skill (e.g. Spring Boot, Docker, Figma)"
                    className="flex-1 rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                  <button
                    type="button"
                    onClick={handleAddSkill}
                    className="inline-flex items-center gap-1 rounded-xl bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white hover:bg-slate-800"
                  >
                    <Plus className="h-3.5 w-3.5" />
                    Add
                  </button>
                </div>

                <div className="mt-3 flex flex-wrap gap-2">
                  {skills.length === 0 ? (
                    <span className="text-xs text-slate-500">
                      No skills listed yet. Upload a PDF resume or add skills above.
                    </span>
                  ) : (
                    skills.map((skill) => (
                      <span
                        key={skill.name}
                        className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-semibold ${
                          skill.source === 'RESUME_PARSED'
                            ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
                            : 'border-slate-300 bg-white text-slate-700'
                        }`}
                      >
                        {skill.source === 'RESUME_PARSED' && <Sparkles className="h-3 w-3" />}
                        <span>{skill.name}</span>
                        <button
                          type="button"
                          onClick={() => handleRemoveSkill(skill.name)}
                          aria-label={`Remove ${skill.name}`}
                          className="rounded-full p-0.5 hover:bg-black/10"
                        >
                          <X className="h-3 w-3" />
                        </button>
                      </span>
                    ))
                  )}
                </div>
              </div>

              <div className="grid gap-5 sm:grid-cols-2">
                <div>
                  <label className="block text-sm font-medium text-slate-700">Education</label>
                  <textarea
                    rows={2}
                    value={form.education}
                    onChange={handleChange('education')}
                    placeholder="B.Tech in Computer Science"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">
                    Certifications
                  </label>
                  <textarea
                    rows={2}
                    value={form.certifications}
                    onChange={handleChange('certifications')}
                    placeholder="AWS Certified Solutions Architect"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
              </div>

              <div className="grid gap-5 sm:grid-cols-2">
                <div>
                  <label className="block text-sm font-medium text-slate-700">LinkedIn URL</label>
                  <input
                    type="url"
                    value={form.linkedinUrl}
                    onChange={handleChange('linkedinUrl')}
                    placeholder="https://linkedin.com/in/username"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Portfolio URL</label>
                  <input
                    type="url"
                    value={form.portfolioUrl}
                    onChange={handleChange('portfolioUrl')}
                    placeholder="https://github.com/username"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
              </div>

              <div className="flex justify-end pt-2">
                <button
                  type="submit"
                  disabled={saving}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-700 disabled:opacity-60"
                >
                  {saving ? <Loader2 className="h-4 w-4 animate-spin" /> : <Save className="h-4 w-4" />}
                  {saving ? 'Saving...' : 'Save Changes'}
                </button>
              </div>
            </form>
          )}
        </div>

        {/* Resume Section */}
        <section id="resume" className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
            <div>
              <h2 className="text-xl font-bold text-slate-900">Resume</h2>
              <p className="mt-1 text-sm text-slate-600">
                Upload, preview, replace, or remove your resume here. Accepted format:{' '}
                <strong>PDF (.pdf)</strong> only, max <strong>5 MB</strong>.
              </p>
            </div>
            <label className="inline-flex cursor-pointer items-center gap-2 self-start rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-700">
              {uploading ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <Upload className="h-4 w-4" />
              )}
              <span>{uploading ? 'Uploading...' : 'Upload PDF Resume'}</span>
              <input
                type="file"
                accept="application/pdf,.pdf"
                onChange={handleUploadResume}
                disabled={uploading}
                className="hidden"
              />
            </label>
          </div>

          {resumeMsg.error && (
            <div className="mt-4 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{resumeMsg.error}</span>
            </div>
          )}

          {resumeMsg.success && (
            <div className="mt-4 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{resumeMsg.success}</span>
            </div>
          )}

          <div className="mt-6 space-y-4">
            {resumes.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-300 bg-slate-50 px-4 py-10 text-center text-sm text-slate-500">
                <FileText className="mx-auto h-8 w-8 text-slate-300" />
                <p className="mt-2 font-medium text-slate-700">No resume uploaded yet</p>
                <p className="mt-1 text-xs">
                  Upload a PDF resume above before applying to job openings.
                </p>
              </div>
            ) : (
              resumes.map((resume) => {
                const isBusy = busyResumeId === resume.id;
                return (
                  <div key={resume.id} className="rounded-xl border border-slate-200 p-4">
                    <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                      <div className="flex items-start gap-3">
                        <div className="rounded-lg bg-indigo-50 p-2 text-indigo-600">
                          <FileText className="h-5 w-5" />
                        </div>
                        <div>
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-semibold text-slate-900">{resume.fileName}</span>
                            {resume.primary && (
                              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
                                <Star className="h-3 w-3" />
                                Primary
                              </span>
                            )}
                            <span
                              className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getParseBadge(
                                resume.parseStatus
                              )}`}
                            >
                              {resume.parseStatus || 'UPLOADED'}
                            </span>
                          </div>
                          <p className="mt-0.5 text-xs text-slate-500">
                            {formatFileSize(resume.fileSize)} • Uploaded{' '}
                            {formatDateTime(resume.uploadedAt)}
                          </p>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-2">
                        <button
                          type="button"
                          onClick={() =>
                            setPreviewTarget({ id: resume.id, fileName: resume.fileName })
                          }
                          className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                        >
                          <Eye className="h-3.5 w-3.5" />
                          Preview
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDownloadResume(resume)}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <Download className="h-3.5 w-3.5" />
                          Download
                        </button>
                        <label className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50">
                          <Upload className="h-3.5 w-3.5" />
                          Replace
                          <input
                            type="file"
                            accept="application/pdf,.pdf"
                            onChange={(e) => handleReplaceResume(resume.id, e)}
                            disabled={isBusy}
                            className="hidden"
                          />
                        </label>
                        <button
                          type="button"
                          disabled={isBusy}
                          onClick={() => handleReparseResume(resume.id)}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                        >
                          <RefreshCw className={`h-3.5 w-3.5 ${isBusy ? 'animate-spin' : ''}`} />
                          Re-scan
                        </button>
                        {!resume.primary && (
                          <button
                            type="button"
                            disabled={isBusy}
                            onClick={() => handleSetPrimary(resume.id)}
                            className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                          >
                            Set Primary
                          </button>
                        )}
                        <button
                          type="button"
                          disabled={isBusy}
                          onClick={() => handleDeleteResume(resume)}
                          className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-3 py-1.5 text-xs font-semibold text-rose-600 hover:bg-rose-50 disabled:opacity-50"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                          Remove
                        </button>
                      </div>
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </section>

        {/* Delete Account (Candidates Only) */}
        {isCandidateRole && (
          <section
            id="delete-account"
            className="rounded-2xl border border-rose-200 bg-white p-8 shadow-sm"
          >
            <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
              <div>
                <h2 className="text-xl font-bold text-rose-800">Delete Account</h2>
                <p className="mt-1 text-sm text-slate-600">
                  Permanently delete your candidate account after reauthenticating and confirming via
                  your verified email address.
                </p>
              </div>
              {!showDeletePanel && !deletionStatus?.hasPending && (
                <button
                  type="button"
                  onClick={() => {
                    setDeleteFeedback({ error: '', success: '' });
                    setShowDeletePanel(true);
                  }}
                  className="inline-flex items-center gap-2 self-start rounded-xl border border-rose-300 bg-rose-50 px-4 py-2.5 text-sm font-semibold text-rose-700 transition hover:bg-rose-100"
                >
                  <Trash2 className="h-4 w-4" />
                  Delete Account
                </button>
              )}
            </div>

            <div className="mt-4 rounded-xl border border-rose-100 bg-rose-50/70 p-4 text-xs text-rose-900">
              <p className="font-semibold">What happens when you delete your account:</p>
              <ul className="mt-2 list-disc space-y-1 pl-5">
                <li>
                  <strong>Profile &amp; Access:</strong> All active sessions are revoked immediately
                  and your login email, name, phone, links, and profile details are anonymized.
                </li>
                <li>
                  <strong>Resumes &amp; Files:</strong> All uploaded resumes and profile pictures are
                  permanently deleted from storage.
                </li>
                <li>
                  <strong>Saved Jobs &amp; Notifications:</strong> Your saved vacancies, skills, and
                  in-app notifications are permanently removed.
                </li>
                <li>
                  <strong>Applications:</strong> Personal fields are cleared while non-identifying
                  hiring pipeline records are retained for company compliance. Job openings and
                  company data are never deleted.
                </li>
              </ul>
            </div>

            {deleteFeedback.error && (
              <div className="mt-4 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{deleteFeedback.error}</span>
              </div>
            )}

            {deleteFeedback.success && (
              <div className="mt-4 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{deleteFeedback.success}</span>
              </div>
            )}

            {deletionStatus?.hasPending ? (
              <form
                onSubmit={async (e) => {
                  e.preventDefault();
                  setDeleteFeedback({ error: '', success: '' });
                  setDeleteBusy(true);
                  try {
                    await profileApi.confirmCandidateAccountDeletion(deleteCode.trim());
                    setDeleteFeedback({
                      error: '',
                      success: 'Your account has been permanently deleted. Signing out...',
                    });
                    logout();
                    navigate('/login', {
                      replace: true,
                      state: {
                        notice: 'Your candidate account has been permanently deleted and active sessions revoked.',
                      },
                    });
                  } catch (err) {
                    setDeleteFeedback({
                      error: extractApiError(err, 'Unable to confirm account deletion.').message,
                      success: '',
                    });
                  } finally {
                    setDeleteBusy(false);
                  }
                }}
                className="mt-5 space-y-4 rounded-xl border border-rose-200 bg-rose-50/40 p-5"
              >
                <p className="text-sm font-semibold text-rose-900">
                  Confirmation Required — Check {deletionStatus.verifiedEmail}
                </p>
                <p className="text-xs text-slate-600">
                  Enter the 6-digit confirmation code sent to your verified email address. Deletion
                  will not begin until you submit a valid code.
                </p>
                {deletionStatus.emailDiagnostics && (
                  <div className="rounded-lg border border-indigo-200 bg-indigo-50/70 px-3 py-2 text-xs text-indigo-900">
                    <p className="font-semibold">
                      Email Status:{' '}
                      {deletionStatus.emailNotificationStatus === 'DELIVERED'
                        ? 'Delivered'
                        : deletionStatus.emailNotificationStatus === 'BOUNCED'
                          ? 'Bounced'
                          : deletionStatus.emailNotificationStatus === 'DEFERRED'
                            ? 'Deferred'
                            : deletionStatus.emailNotificationStatus === 'FAILED'
                              ? 'Failed'
                              : 'Accepted by mail provider'}
                    </p>
                    <p className="mt-0.5 text-[11px] text-indigo-800">
                      Recipient: {deletionStatus.emailDiagnostics.recipient || deletionStatus.verifiedEmail}
                      {deletionStatus.emailDiagnostics.providerHost &&
                        ` • Provider: ${deletionStatus.emailDiagnostics.providerHost}`}
                      {deletionStatus.emailDiagnostics.smtpResponse &&
                        ` • SMTP: ${deletionStatus.emailDiagnostics.smtpResponse}`}
                      {deletionStatus.emailDiagnostics.messageId &&
                        ` • Message-ID: ${deletionStatus.emailDiagnostics.messageId}`}
                    </p>
                  </div>
                )}
                <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
                  <input
                    type="text"
                    inputMode="numeric"
                    maxLength={6}
                    value={deleteCode}
                    onChange={(e) => setDeleteCode(e.target.value.replace(/\D/g, ''))}
                    placeholder="6-digit confirmation code"
                    required
                    className="w-full rounded-xl border border-rose-300 bg-white px-3.5 py-2 text-sm tracking-widest sm:max-w-xs"
                  />
                  <button
                    type="submit"
                    disabled={deleteBusy || deleteCode.length !== 6}
                    className="inline-flex items-center justify-center gap-2 rounded-xl bg-rose-700 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-800 disabled:opacity-50"
                  >
                    {deleteBusy && <Loader2 className="h-4 w-4 animate-spin" />}
                    Confirm &amp; Delete Account
                  </button>
                </div>
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    disabled={deleteBusy}
                    onClick={async () => {
                      setDeleteFeedback({ error: '', success: '' });
                      setDeleteBusy(true);
                      try {
                        const res = await profileApi.resendCandidateAccountDeletion();
                        setDeletionStatus(res?.data || null);
                        setDeleteFeedback({
                          error: '',
                          success:
                            res?.data?.emailNotificationMessage ||
                            `Accepted by mail provider for ${res?.data?.verifiedEmail || email}. Final inbox delivery can take time and depends on your mail system.`,
                        });
                      } catch (err) {
                        setDeleteFeedback({
                          error: extractApiError(err, 'Unable to resend confirmation code.').message,
                          success: '',
                        });
                      } finally {
                        setDeleteBusy(false);
                      }
                    }}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                  >
                    Resend Code
                  </button>
                  <button
                    type="button"
                    disabled={deleteBusy}
                    onClick={async () => {
                      setDeleteFeedback({ error: '', success: '' });
                      setDeleteBusy(true);
                      try {
                        const res = await profileApi.cancelCandidateAccountDeletion();
                        setDeletionStatus(res?.data || null);
                        setDeleteCode('');
                        setShowDeletePanel(false);
                        setDeleteFeedback({
                          error: '',
                          success: 'Account deletion request cancelled.',
                        });
                      } catch (err) {
                        setDeleteFeedback({
                          error: extractApiError(err, 'Unable to cancel deletion request.').message,
                          success: '',
                        });
                      } finally {
                        setDeleteBusy(false);
                      }
                    }}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                  >
                    Cancel Deletion
                  </button>
                </div>
              </form>
            ) : (
              showDeletePanel && (
                <form
                  onSubmit={async (e) => {
                    e.preventDefault();
                    setDeleteFeedback({ error: '', success: '' });
                    setDeleteBusy(true);
                    try {
                      const res = await profileApi.requestCandidateAccountDeletion(
                        deletePassword,
                        deleteConfirmText.trim()
                      );
                      setDeletionStatus(res?.data || null);
                      setDeletePassword('');
                      setDeleteConfirmText('');
                      setDeleteFeedback({
                        error: '',
                        success:
                          res?.data?.emailNotificationMessage ||
                          `Accepted by mail provider for ${res?.data?.verifiedEmail || email}. Final inbox delivery can take time and depends on your mail system.`,
                      });
                    } catch (err) {
                      setDeleteFeedback({
                        error: extractApiError(err, 'Unable to initiate account deletion.').message,
                        success: '',
                      });
                    } finally {
                      setDeleteBusy(false);
                    }
                  }}
                  className="mt-5 space-y-4 rounded-xl border border-rose-200 bg-rose-50/40 p-5"
                >
                  <div className="grid gap-4 sm:grid-cols-2">
                    <div>
                      <label className="block text-xs font-semibold uppercase tracking-wide text-slate-700">
                        Current Password (Reauthenticate)
                      </label>
                      <input
                        type="password"
                        required
                        value={deletePassword}
                        onChange={(e) => setDeletePassword(e.target.value)}
                        placeholder="Enter your current password"
                        className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-semibold uppercase tracking-wide text-slate-700">
                        Type DELETE to confirm
                      </label>
                      <input
                        type="text"
                        required
                        value={deleteConfirmText}
                        onChange={(e) => setDeleteConfirmText(e.target.value)}
                        placeholder="DELETE"
                        className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                      />
                    </div>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="submit"
                      disabled={
                        deleteBusy ||
                        !deletePassword ||
                        deleteConfirmText.trim().toUpperCase() !== 'DELETE'
                      }
                      className="inline-flex items-center gap-2 rounded-xl bg-rose-700 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-800 disabled:opacity-50"
                    >
                      {deleteBusy && <Loader2 className="h-4 w-4 animate-spin" />}
                      Send Deletion Confirmation Email
                    </button>
                    <button
                      type="button"
                      disabled={deleteBusy}
                      onClick={() => {
                        setShowDeletePanel(false);
                        setDeletePassword('');
                        setDeleteConfirmText('');
                        setDeleteFeedback({ error: '', success: '' });
                      }}
                      className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      Cancel
                    </button>
                  </div>
                </form>
              )
            )}
          </section>
        )}
      </main>

      {previewTarget && (
        <ResumePreviewModal
          resumeId={previewTarget.id}
          fileName={previewTarget.fileName}
          onClose={() => setPreviewTarget(null)}
        />
      )}

      <Footer />
    </div>
  );
}
