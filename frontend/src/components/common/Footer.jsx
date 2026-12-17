import { Briefcase } from 'lucide-react';
import { Link } from 'react-router-dom';

export default function Footer() {
  return (
    <footer className="border-t border-slate-200 bg-white">
      <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-4 px-4 py-8 text-sm text-slate-500 sm:flex-row sm:px-6 lg:px-8">
        <div className="flex items-center gap-2 font-semibold text-slate-800">
          <Briefcase className="h-4 w-4 text-indigo-600" />
          <span>TalentPulse ATS</span>
        </div>
        <div className="flex flex-wrap items-center justify-center gap-5 text-xs font-medium text-slate-600">
          <Link to="/jobs" className="hover:text-indigo-600">
            Jobs
          </Link>
          <Link to="/company-registration" className="hover:text-indigo-600">
            Company Registration
          </Link>
        </div>
        <p>&copy; {new Date().getFullYear()} TalentPulse ATS</p>
      </div>
    </footer>
  );
}


 
