import {
  Bell,
  Briefcase,
  Building2,
  CheckCheck,
  LogOut,
  Menu,
  Shield,
  ShieldAlert,
  ShieldCheck,
  UserCheck,
  UserCircle2,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import { useAuth } from '../../context/AuthContext';
import { getRoleDashboardPath } from '../../utils/authStorage';
import { formatDateTime } from '../../utils/formatters';

const ROLE_LINKS = {
  CANDIDATE: [
    { to: '/candidate/dashboard', label: 'Dashboard' },
    { to: '/jobs', label: 'Jobs' },
    { to: '/candidate/applications', label: 'Applications' },
    { to: '/candidate/interviews', label: 'Interviews' },
    { to: '/candidate/saved-jobs', label: 'Saved' },
    { to: '/candidate/profile', label: 'Profile' },
    { to: '/candidate/settings', label: 'Settings' },
    { to: '/candidate/support', label: 'Support' },
  ],
  RECRUITER: [
    { to: '/recruiter/dashboard', label: 'Analytics' },
    { to: '/manage/jobs', label: 'Jobs' },
    { to: '/manage/applications', label: 'Applications' },
    { to: '/manage/interviews', label: 'Interviews' },
    { to: '/manage/offers', label: 'Offers' },
    { to: '/manage/onboarding', label: 'Onboarding' },
    { to: '/manage/reports', label: 'Reports' },
    { to: '/interviewer/interviews', label: 'My Panel' },
    { to: '/recruiter/profile', label: 'Profile' },
  ],
  INTERVIEWER: [
    { to: '/interviewer/dashboard', label: 'Dashboard' },
    { to: '/interviewer/interviews', label: 'My Interviews' },
    { to: '/interviewer/profile', label: 'Profile' },
    { to: '/notifications', label: 'Notifications' },
  ],
  COMPANY_ADMIN: [
    { to: '/company/dashboard', label: 'Company Hub' },
    { to: '/company/team', label: 'Team & Access' },
    { to: '/company/jobs', label: 'Job Management' },
    { to: '/manage/applications', label: 'Applications' },
    { to: '/manage/interviews', label: 'Interviews' },
    { to: '/manage/offers', label: 'Offers' },
    { to: '/manage/onboarding', label: 'Onboarding' },
    { to: '/manage/reports', label: 'Reports' },
  ],
  SUPER_ADMIN: [
    { to: '/admin/dashboard', label: 'Platform' },
    { to: '/admin/users', label: 'Users' },
    { to: '/admin/settings', label: 'Settings' },
    { to: '/admin/audit-logs', label: 'Audit' },
    { to: '/manage/reports', label: 'Reports' },
    { to: '/manage/jobs', label: 'Jobs' },
  ],
  ADMIN: [
    { to: '/admin/dashboard', label: 'Platform' },
    { to: '/admin/users', label: 'Users' },
    { to: '/admin/settings', label: 'Settings' },
    { to: '/admin/audit-logs', label: 'Audit' },
    { to: '/manage/reports', label: 'Reports' },
    { to: '/manage/jobs', label: 'Jobs' },
  ],
};

const ROLE_BADGES = {
  CANDIDATE: { label: 'Candidate', icon: UserCircle2, classes: 'bg-indigo-50 text-indigo-700' },
  RECRUITER: { label: 'Recruiter / HR', icon: UserCheck, classes: 'bg-amber-50 text-amber-800' },
  INTERVIEWER: { label: 'Interviewer', icon: UserCheck, classes: 'bg-violet-50 text-violet-700' },
  COMPANY_ADMIN: {
    label: 'Company Admin',
    icon: Building2,
    classes: 'bg-emerald-50 text-emerald-800',
  },
  SUPER_ADMIN: { label: 'Super Admin', icon: ShieldCheck, classes: 'bg-blue-50 text-blue-800' },
  ADMIN: { label: 'Super Admin', icon: Shield, classes: 'bg-blue-50 text-blue-800' },
};

export default function Navbar() {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const notifContainerRef = useRef(null);
  const [notifFeed, setNotifFeed] = useState({ unreadCount: 0, notifications: [] });
  const [dismissedAccessDeniedKey, setDismissedAccessDeniedKey] = useState(null);
  const { isAuthenticated, loading: authLoading, user, profilePicture, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const isHome = location.pathname === '/';
  const accessDeniedMessage =
    location.state?.accessDenied && dismissedAccessDeniedKey !== location.key
      ? location.state.accessDenied
      : '';

  const roleLinks = user ? ROLE_LINKS[user.role] || [] : [];
  const isCompanyAdmin = isAuthenticated && user?.role === 'COMPANY_ADMIN';
  const badge = user ? ROLE_BADGES[user.role] : null;
  const BadgeIcon = badge?.icon;

  const loadNotifications = useCallback(async () => {
    if (authLoading || !isAuthenticated) {
      setNotifFeed({ unreadCount: 0, notifications: [] });
      return;
    }
    try {
      const res = await recruitmentApi.getNotifications(false);
      if (res?.data) {
        setNotifFeed(res.data);
      }
    } catch {
      // Non-fatal in navbar
    }
  }, [authLoading, isAuthenticated]);

  useEffect(() => {
    loadNotifications();
  }, [loadNotifications, location.pathname]);

  useEffect(() => {
    const handler = () => loadNotifications();
    window.addEventListener('talentpulse:notifications-updated', handler);
    return () => window.removeEventListener('talentpulse:notifications-updated', handler);
  }, [loadNotifications]);

  useEffect(() => {
    if (!notifOpen) return undefined;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        setNotifOpen(false);
      }
    };
    const handleClickOutside = (e) => {
      if (notifContainerRef.current && !notifContainerRef.current.contains(e.target)) {
        setNotifOpen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    document.addEventListener('mousedown', handleClickOutside);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [notifOpen]);

  useEffect(() => {
    if (!isCompanyAdmin || !mobileOpen) return;
    const handleEscape = (e) => {
      if (e.key === 'Escape') setMobileOpen(false);
    };
    window.addEventListener('keydown', handleEscape);
    return () => window.removeEventListener('keydown', handleEscape);
  }, [isCompanyAdmin, mobileOpen]);

  useEffect(() => {
    if (!isCompanyAdmin) {
      document.body.classList.remove('company-admin-sidebar-layout');
      return;
    }
    document.body.classList.add('company-admin-sidebar-layout');
    return () => {
      document.body.classList.remove('company-admin-sidebar-layout');
    };
  }, [isCompanyAdmin]);

  const handleMarkAllRead = async () => {
    try {
      const res = await recruitmentApi.markAllNotificationsRead();
      if (res?.data) setNotifFeed(res.data);
    } catch {
      // Ignore transient failure
    }
  };

  const handleLogout = () => {
    logout();
    setMobileOpen(false);
    setNotifOpen(false);
    navigate('/login');
  };

  return (
    <>
      <header
        className={`sticky top-0 z-40 border-b border-slate-200 bg-white/95 backdrop-blur ${
          isCompanyAdmin ? 'md:-ml-60' : ''
        }`}
      >
        <div
          className={`mx-auto flex items-center justify-between gap-4 px-4 py-3.5 sm:px-6 lg:px-8 ${
            isCompanyAdmin ? 'max-w-none' : 'max-w-7xl'
          }`}
        >
        <div className={isCompanyAdmin ? 'flex items-center gap-2.5' : 'contents'}>
          {isCompanyAdmin && (
            <button
              type="button"
              onClick={() => setMobileOpen((prev) => !prev)}
              className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 md:hidden"
              aria-label="Toggle navigation menu"
              aria-expanded={mobileOpen}
              aria-controls="company-admin-mobile-drawer"
            >
              {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
            </button>
          )}
          <Link
            to={isAuthenticated ? getRoleDashboardPath(user.role) : '/'}
            className="flex shrink-0 items-center gap-2.5 text-slate-900"
          >
            <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-indigo-600 text-white shadow-sm">
              <Briefcase className="h-5 w-5" />
            </span>
            <span className="text-lg font-bold tracking-tight">
              TalentPulse <span className="text-indigo-600">ATS</span>
            </span>
          </Link>
        </div>

        {!isCompanyAdmin && (
          <nav className="hidden items-center gap-4 text-sm font-medium text-slate-600 lg:gap-6 md:flex">
            {isAuthenticated ? (
              <>
                <Link to="/" className="transition hover:text-indigo-600">
                  Home
                </Link>
                {roleLinks.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    className={({ isActive }) =>
                      `transition hover:text-indigo-600 ${
                        isActive ? 'font-semibold text-indigo-600' : 'text-slate-600'
                      }`
                    }
                  >
                    {item.label}
                  </NavLink>
                ))}
              </>
            ) : (
              <>
                <Link to="/jobs" className="transition hover:text-indigo-600">
                  Browse Jobs
                </Link>
                <Link to="/company-registration" className="transition hover:text-indigo-600">
                  For Companies
                </Link>
                <a href={isHome ? '#features' : '/#features'} className="transition hover:text-indigo-600">
                  Features
                </a>
                <a
                  href={isHome ? '#how-it-works' : '/#how-it-works'}
                  className="transition hover:text-indigo-600"
                >
                  How It Works
                </a>
                <a
                  href={isHome ? '#system-status' : '/#system-status'}
                  className="transition hover:text-indigo-600"
                >
                  System Status
                </a>
              </>
            )}
          </nav>
        )}

        <div className={`hidden items-center gap-3 md:flex ${isCompanyAdmin ? 'shrink-0' : ''}`}>
          {isAuthenticated ? (
            <>
              <div ref={notifContainerRef} className="relative">
                <button
                  type="button"
                  onClick={() => setNotifOpen((prev) => !prev)}
                  aria-label="Notifications"
                  aria-expanded={notifOpen}
                  className="relative rounded-lg p-2 text-slate-600 transition hover:bg-slate-100 hover:text-indigo-600"
                >
                  <Bell className="h-5 w-5" />
                  {notifFeed.unreadCount > 0 && (
                    <span className="absolute right-1 top-1 flex h-4 min-w-[16px] items-center justify-center rounded-full bg-indigo-600 px-1 text-[10px] font-bold text-white">
                      {notifFeed.unreadCount > 9 ? '9+' : notifFeed.unreadCount}
                    </span>
                  )}
                </button>

                {notifOpen && (
                  <div className="absolute right-0 mt-2 w-80 rounded-2xl border border-slate-200 bg-white p-3 shadow-xl">
                    <div className="flex items-center justify-between gap-2 border-b border-slate-100 pb-2">
                      <span className="text-xs font-bold text-slate-900">
                        Notifications ({notifFeed.unreadCount} unread)
                      </span>
                      <div className="flex items-center gap-2">
                        {notifFeed.unreadCount > 0 && (
                          <button
                            type="button"
                            onClick={handleMarkAllRead}
                            className="inline-flex items-center gap-1 text-[11px] font-semibold text-indigo-600 hover:text-indigo-700"
                          >
                            <CheckCheck className="h-3.5 w-3.5" />
                            Mark all read
                          </button>
                        )}
                        <button
                          type="button"
                          onClick={() => setNotifOpen(false)}
                          aria-label="Close notifications panel"
                          className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
                        >
                          <X className="h-4 w-4" />
                        </button>
                      </div>
                    </div>

                    <div className="mt-2 max-h-64 space-y-2 overflow-y-auto">
                      {notifFeed.notifications.length === 0 ? (
                        <p className="py-4 text-center text-xs text-slate-500">
                          No notifications yet.
                        </p>
                      ) : (
                        notifFeed.notifications.slice(0, 5).map((n) => (
                          <div
                            key={n.id}
                            className={`rounded-xl p-2.5 text-xs ${
                              n.read ? 'bg-slate-50' : 'bg-indigo-50/70'
                            }`}
                          >
                            <p className="font-semibold text-slate-900">{n.title}</p>
                            <p className="mt-0.5 text-slate-600">{n.message}</p>
                            <p className="mt-1 text-[10px] text-slate-400">
                              {formatDateTime(n.createdAt)}
                            </p>
                          </div>
                        ))
                      )}
                    </div>

                    <div className="mt-2 border-t border-slate-100 pt-2 text-center">
                      <Link
                        to="/notifications"
                        onClick={() => setNotifOpen(false)}
                        className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
                      >
                        Open Notification Center &rarr;
                      </Link>
                    </div>
                  </div>
                )}
              </div>

              {badge && BadgeIcon && (
                <span
                  className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold ${badge.classes}`}
                >
                  <BadgeIcon className="h-3.5 w-3.5" />
                  {badge.label}
                </span>
              )}
              {(user.role === 'CANDIDATE' || user.role === 'RECRUITER' || user.role === 'INTERVIEWER') && (
                <Link
                  to={
                    user.role === 'CANDIDATE'
                      ? '/candidate/profile'
                      : user.role === 'RECRUITER'
                        ? '/recruiter/profile'
                        : '/interviewer/profile'
                  }
                  title="Open profile"
                  className="flex h-8 w-8 shrink-0 items-center justify-center overflow-hidden rounded-full border border-slate-200 bg-indigo-50 text-xs font-bold text-indigo-700 transition hover:border-indigo-300"
                >
                  {profilePicture ? (
                    <img
                      src={profilePicture}
                      alt={user.fullName || 'Profile'}
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    (user.fullName || 'U').slice(0, 2).toUpperCase()
                  )}
                </Link>
              )}
              <span className="max-w-[160px] truncate text-sm font-medium text-slate-700">
                {user.fullName}
              </span>
              <button
                type="button"
                onClick={handleLogout}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-50"
              >
                <LogOut className="h-3.5 w-3.5" />
                Sign Out
              </button>
            </>
          ) : (
            <>
              <Link
                to="/login"
                className="rounded-lg px-3.5 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-100"
              >
                Sign In
              </Link>
              <Link
                to="/register"
                className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-700"
              >
                Create Account
              </Link>
            </>
          )}
        </div>

        {!isCompanyAdmin && (
          <button
            type="button"
            onClick={() => setMobileOpen((prev) => !prev)}
            className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 md:hidden"
            aria-label="Toggle navigation menu"
            aria-expanded={mobileOpen}
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        )}
      </div>

      {mobileOpen && !isCompanyAdmin && (
        <div className="border-t border-slate-200 bg-white px-4 py-3 md:hidden">
          <div className="flex flex-col gap-3 text-sm font-medium text-slate-700">
            {isAuthenticated ? (
              <>
                <div className="flex items-center justify-between border-b border-slate-100 pb-2">
                  <span className="font-semibold text-slate-900">{user.fullName}</span>
                  {badge && (
                    <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${badge.classes}`}>
                      {badge.label}
                    </span>
                  )}
                </div>
                <Link to="/" onClick={() => setMobileOpen(false)}>
                  Home
                </Link>
                {roleLinks.map((item) => (
                  <Link key={item.to} to={item.to} onClick={() => setMobileOpen(false)}>
                    {item.label}
                  </Link>
                ))}
                <Link to="/notifications" onClick={() => setMobileOpen(false)}>
                  Notifications ({notifFeed.unreadCount})
                </Link>
                <button
                  type="button"
                  onClick={handleLogout}
                  className="mt-1 inline-flex items-center justify-center gap-1.5 rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700"
                >
                  <LogOut className="h-3.5 w-3.5" />
                  Sign Out
                </button>
              </>
            ) : (
              <>
                <Link to="/jobs" onClick={() => setMobileOpen(false)}>
                  Browse Jobs
                </Link>
                <Link to="/company-registration" onClick={() => setMobileOpen(false)}>
                  For Companies
                </Link>
                <a href={isHome ? '#features' : '/#features'} onClick={() => setMobileOpen(false)}>
                  Features
                </a>
                <a
                  href={isHome ? '#how-it-works' : '/#how-it-works'}
                  onClick={() => setMobileOpen(false)}
                >
                  How It Works
                </a>
                <a
                  href={isHome ? '#system-status' : '/#system-status'}
                  onClick={() => setMobileOpen(false)}
                >
                  System Status
                </a>
                <div className="mt-2 flex flex-col gap-2 border-t border-slate-100 pt-3">
                  <Link
                    to="/login"
                    onClick={() => setMobileOpen(false)}
                    className="rounded-lg border border-slate-300 px-3 py-2 text-center font-semibold text-slate-700"
                  >
                    Sign In
                  </Link>
                  <Link
                    to="/register"
                    onClick={() => setMobileOpen(false)}
                    className="rounded-lg bg-indigo-600 px-3 py-2 text-center font-semibold text-white"
                  >
                    Create Account
                  </Link>
                </div>
              </>
            )}
          </div>
        </div>
      )}
      {accessDeniedMessage && (
        <div className="border-t border-rose-200 bg-rose-50 px-4 py-2.5 text-rose-800">
          <div className="mx-auto flex max-w-7xl items-center justify-between gap-3 text-xs font-medium sm:text-sm">
            <div className="flex items-center gap-2">
              <ShieldAlert className="h-4 w-4 shrink-0 text-rose-600" />
              <span>{accessDeniedMessage}</span>
            </div>
            <button
              type="button"
              onClick={() => setDismissedAccessDeniedKey(location.key || 'dismissed')}
              aria-label="Dismiss access denied notice"
              className="rounded p-1 text-rose-500 hover:bg-rose-100 hover:text-rose-700"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>
      )}
    </header>

      {isCompanyAdmin && mobileOpen && (
        <div className="fixed inset-0 z-50 flex md:hidden" role="dialog" aria-modal="true" aria-label="Company Admin navigation">
          <div
            className="fixed inset-0 bg-slate-900/40 backdrop-blur-[1px]"
            onClick={() => setMobileOpen(false)}
            aria-hidden="true"
          />
          <aside
            id="company-admin-mobile-drawer"
            className="relative z-10 flex h-full w-72 max-w-[85vw] flex-col overflow-y-auto border-r border-slate-200 bg-white shadow-2xl"
          >
            <div className="flex items-center justify-between border-b border-slate-200 px-4 py-3.5">
              <div className="min-w-0">
                <div className="truncate text-sm font-bold text-slate-900">{user.fullName}</div>
                {badge && (
                  <span className={`mt-1 inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-[11px] font-semibold ${badge.classes}`}>
                    {BadgeIcon && <BadgeIcon className="h-3 w-3" />}
                    {badge.label}
                  </span>
                )}
              </div>
              <button
                type="button"
                onClick={() => setMobileOpen(false)}
                aria-label="Close navigation menu"
                className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-800"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <nav className="flex-1 space-y-1 px-3 py-4 text-sm font-medium">
              <NavLink
                to="/"
                end
                onClick={() => setMobileOpen(false)}
                className={({ isActive }) =>
                  `flex w-full items-center rounded-xl px-3 py-2.5 transition ${
                    isActive
                      ? 'bg-indigo-50 font-semibold text-indigo-700'
                      : 'text-slate-600 hover:bg-slate-50 hover:text-indigo-600'
                  }`
                }
              >
                Home
              </NavLink>
              {roleLinks.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  onClick={() => setMobileOpen(false)}
                  className={({ isActive }) =>
                    `flex w-full items-center rounded-xl px-3 py-2.5 transition ${
                      isActive
                        ? 'bg-indigo-50 font-semibold text-indigo-700'
                        : 'text-slate-600 hover:bg-slate-50 hover:text-indigo-600'
                    }`
                  }
                >
                  {item.label}
                </NavLink>
              ))}
            </nav>

            <div className="space-y-2 border-t border-slate-200 px-3 py-4 text-sm font-medium">
              <NavLink
                to="/notifications"
                onClick={() => setMobileOpen(false)}
                className={({ isActive }) =>
                  `flex w-full items-center justify-between rounded-xl px-3 py-2.5 transition ${
                    isActive
                      ? 'bg-indigo-50 font-semibold text-indigo-700'
                      : 'text-slate-600 hover:bg-slate-50 hover:text-indigo-600'
                  }`
                }
              >
                <span className="inline-flex items-center gap-2">
                  <Bell className="h-4 w-4" />
                  Notifications
                </span>
                {notifFeed.unreadCount > 0 && (
                  <span className="rounded-full bg-rose-600 px-2 py-0.5 text-[11px] font-bold text-white">
                    {notifFeed.unreadCount > 99 ? '99+' : notifFeed.unreadCount}
                  </span>
                )}
              </NavLink>
              <button
                type="button"
                onClick={handleLogout}
                className="flex w-full items-center justify-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-50"
              >
                <LogOut className="h-3.5 w-3.5" />
                Sign Out
              </button>
            </div>
          </aside>
        </div>
      )}

      {isCompanyAdmin && (
        <aside
          aria-label="Company Admin navigation"
          className="fixed bottom-0 left-0 top-[65px] z-30 hidden w-60 flex-col overflow-y-auto border-r border-slate-200 bg-white px-3 py-5 md:flex"
        >
          <nav className="flex flex-col gap-1 text-sm font-medium">
            <NavLink
              to="/"
              end
              className={({ isActive }) =>
                `flex w-full items-center rounded-xl px-3 py-2.5 transition ${
                  isActive
                    ? 'bg-indigo-50 font-semibold text-indigo-700'
                    : 'text-slate-600 hover:bg-slate-50 hover:text-indigo-600'
                }`
              }
            >
              Home
            </NavLink>
            {roleLinks.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                className={({ isActive }) =>
                  `flex w-full items-center rounded-xl px-3 py-2.5 transition ${
                    isActive
                      ? 'bg-indigo-50 font-semibold text-indigo-700'
                      : 'text-slate-600 hover:bg-slate-50 hover:text-indigo-600'
                  }`
                }
              >
                {item.label}
              </NavLink>
            ))}
          </nav>
        </aside>
      )}
    </>
  );
}
