import { ShieldAlert } from 'lucide-react';
import { Link } from 'react-router-dom';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { getRoleDashboardPath } from '../../utils/authStorage';

export default function UnauthorizedPage() {
  const { user, isAuthenticated } = useAuth();
  const returnPath = isAuthenticated ? getRoleDashboardPath(user.role) : '/';

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="flex flex-1 items-center justify-center px-4 py-16">
        <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-8 text-center shadow-md">
          <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-rose-50 text-rose-600">
            <ShieldAlert className="h-6 w-6" />
          </div>
          <h1 className="mt-4 text-xl font-bold text-slate-900">Access Restricted</h1>
          <p className="mt-2 text-sm text-slate-600">
            Your current role{user ? ` (${user.role})` : ''} does not have permission to view this
            page.
          </p>
          <Link
            to={returnPath}
            className="mt-6 inline-flex items-center justify-center rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700"
          >
            Go to Your Workspace
          </Link>
        </div>
      </main>

      <Footer />
    </div>
  );
}
