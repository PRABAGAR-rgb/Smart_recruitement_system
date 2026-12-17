import {
  AlertCircle,
  Bell,
  Briefcase,
  Calendar,
  CheckCheck,
  CheckCircle2,
  Loader2,
  Sparkles,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime } from '../../utils/formatters';

function resolveTargetLink(notification, role) {
  if (notification.relatedEntityType === 'OFFER') {
    return role === 'CANDIDATE' ? '/candidate/applications' : '/manage/offers';
  }
  if (notification.relatedEntityType === 'ONBOARDING') {
    return role === 'CANDIDATE' ? '/candidate/dashboard' : '/manage/onboarding';
  }
  if (notification.relatedEntityType === 'INTERVIEW') {
    if (role === 'CANDIDATE') return '/candidate/interviews';
    if (role === 'INTERVIEWER') return '/interviewer/interviews';
    return '/manage/interviews';
  }
  if (notification.relatedEntityType === 'APPLICATION') {
    return role === 'CANDIDATE' ? '/candidate/applications' : '/manage/jobs';
  }
  if (notification.relatedEntityType === 'JOB' && notification.relatedEntityId) {
    return role === 'CANDIDATE'
      ? `/jobs/${notification.relatedEntityId}`
      : `/manage/jobs/${notification.relatedEntityId}/applications`;
  }
  return null;
}

function getTypeBadge(type) {
  switch (type) {
    case 'NEW_APPLICATION':
      return { label: 'New Application', icon: Briefcase, classes: 'bg-indigo-50 text-indigo-700' };
    case 'INTERVIEW_SCHEDULED':
    case 'INTERVIEW_UPDATED':
    case 'INTERVIEW_CANCELLED':
      return { label: 'Interview', icon: Calendar, classes: 'bg-violet-50 text-violet-700' };
    case 'OFFER_SENT':
    case 'OFFER_ACCEPTED':
      return { label: 'Offer', icon: Sparkles, classes: 'bg-emerald-50 text-emerald-700' };
    case 'OFFER_DECLINED':
    case 'OFFER_WITHDRAWN':
    case 'OFFER_EXPIRED':
      return { label: 'Offer Update', icon: Bell, classes: 'bg-amber-50 text-amber-800' };
    case 'ONBOARDING_CREATED':
      return { label: 'Onboarding', icon: CheckCircle2, classes: 'bg-sky-50 text-sky-700' };
    case 'APPLICATION_STATUS':
      return { label: 'Status Update', icon: Sparkles, classes: 'bg-emerald-50 text-emerald-700' };
    default:
      return { label: 'System', icon: Bell, classes: 'bg-slate-100 text-slate-700' };
  }
}

export default function NotificationsPage() {
  const { user } = useAuth();
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [feed, setFeed] = useState({ unreadCount: 0, notifications: [] });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadFeed = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.getNotifications(unreadOnly);
      setFeed(res?.data || { unreadCount: 0, notifications: [] });
    } catch (err) {
      setError(extractApiError(err, 'Unable to load notifications.').message);
    } finally {
      setLoading(false);
    }
  }, [unreadOnly]);

  useEffect(() => {
    loadFeed();
  }, [loadFeed]);

  const handleMarkRead = async (id) => {
    try {
      await recruitmentApi.markNotificationRead(id);
      window.dispatchEvent(new Event('talentpulse:notifications-updated'));
      await loadFeed();
    } catch (err) {
      setError(extractApiError(err, 'Unable to mark notification as read.').message);
    }
  };

  const handleMarkAllRead = async () => {
    try {
      const res = await recruitmentApi.markAllNotificationsRead();
      if (res?.data) setFeed(res.data);
      window.dispatchEvent(new Event('talentpulse:notifications-updated'));
    } catch (err) {
      setError(extractApiError(err, 'Unable to mark all notifications as read.').message);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-4xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">Notifications</h1>
            <p className="mt-1 text-sm text-slate-600">
              {feed.unreadCount > 0
                ? `You have ${feed.unreadCount} unread notification${feed.unreadCount === 1 ? '' : 's'}.`
                : 'You are all caught up.'}
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => setUnreadOnly((prev) => !prev)}
              className={`rounded-xl border px-3.5 py-2 text-xs font-semibold transition ${
                unreadOnly
                  ? 'border-indigo-300 bg-indigo-50 text-indigo-700'
                  : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              {unreadOnly ? 'Showing Unread Only' : 'Show Unread Only'}
            </button>
            {feed.unreadCount > 0 && (
              <button
                type="button"
                onClick={handleMarkAllRead}
                className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
              >
                <CheckCheck className="h-3.5 w-3.5" />
                Mark All Read
              </button>
            )}
          </div>
        </div>

        <div className="mt-6 space-y-3">
          {loading ? (
            <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-14 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading notifications...
            </div>
          ) : error ? (
            <div className="flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">
              <AlertCircle className="h-5 w-5 shrink-0" />
              <span>{error}</span>
            </div>
          ) : feed.notifications.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center">
              <Bell className="mx-auto h-10 w-10 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">No notifications yet</h2>
              <p className="mt-1 text-sm text-slate-600">
                {unreadOnly
                  ? 'All your notifications have been read.'
                  : 'Application and recruitment updates will appear here automatically.'}
              </p>
            </div>
          ) : (
            feed.notifications.map((item) => {
              const meta = getTypeBadge(item.type);
              const Icon = meta.icon;
              const link = resolveTargetLink(item, user?.role);
              return (
                <div
                  key={item.id}
                  className={`rounded-2xl border p-5 shadow-sm transition ${
                    item.read
                      ? 'border-slate-200 bg-white'
                      : 'border-indigo-200 bg-indigo-50/30'
                  }`}
                >
                  <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
                    <div className="flex items-start gap-3">
                      <div className={`rounded-xl p-2 ${meta.classes}`}>
                        <Icon className="h-4 w-4" />
                      </div>
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <h2 className="text-sm font-semibold text-slate-900">{item.title}</h2>
                          {!item.read && (
                            <span className="rounded-full bg-indigo-600 px-2 py-0.5 text-[10px] font-semibold text-white">
                              NEW
                            </span>
                          )}
                        </div>
                        <p className="mt-1 text-sm text-slate-600">{item.message}</p>
                        <p className="mt-1.5 text-xs text-slate-400">
                          {formatDateTime(item.createdAt)}
                        </p>
                      </div>
                    </div>

                    <div className="flex shrink-0 items-center gap-2">
                      {link && (
                        <Link
                          to={link}
                          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          View
                        </Link>
                      )}
                      {!item.read && (
                        <button
                          type="button"
                          onClick={() => handleMarkRead(item.id)}
                          className="inline-flex items-center gap-1 rounded-lg bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" />
                          Mark Read
                        </button>
                      )}
                    </div>
                  </div>
                </div>
              );
            })
          )}
        </div>
      </main>

      <Footer />
    </div>
  );
}
