import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  ArrowDown,
  ArrowLeft,
  Building2,
  Loader2,
  ShieldCheck,
  UserRound,
  UsersRound,
} from 'lucide-react';
import { governanceApi } from '../../api/governanceApi';
import { useAuth } from '../../context/AuthContext';
import { getRoleDashboardPath } from '../../utils/authStorage';

const TIER_VISUALS = {
  SUPER_ADMIN: {
    bgColor: '#263B68',
    Icon: ShieldCheck,
  },
  COMPANY_ADMIN: {
    bgColor: '#245B50',
    Icon: Building2,
  },
  RECRUITER: {
    bgColor: '#704A27',
    Icon: UsersRound,
  },
  CANDIDATE: {
    bgColor: '#51416F',
    Icon: UserRound,
  },
};

export default function RoleHierarchyPage() {
  const { user, loading: authLoading } = useAuth();
  const navigate = useNavigate();
  const [tiers, setTiers] = useState([]);
  const [verifying, setVerifying] = useState(true);

  useEffect(() => {
    let active = true;

    async function verifyAndLoadHierarchy() {
      if (authLoading) return;
      if (!user || user.role !== 'SUPER_ADMIN') {
        navigate(getRoleDashboardPath(user?.role), {
          replace: true,
          state: {
            accessDenied: 'Access Denied: Only Super Admin users can view the Role Hierarchy.',
          },
        });
        return;
      }

      setVerifying(true);
      try {
        const res = await governanceApi.getSuperAdminRoleHierarchy();
        if (active) {
          setTiers(res?.data || []);
        }
      } catch {
        if (active) {
          navigate(getRoleDashboardPath(user?.role), {
            replace: true,
            state: {
              accessDenied: 'Access Denied: Super Admin verification failed.',
            },
          });
        }
      } finally {
        if (active) {
          setVerifying(false);
        }
      }
    }

    verifyAndLoadHierarchy();
    return () => {
      active = false;
    };
  }, [authLoading, user, navigate]);

  if (authLoading || verifying || user?.role !== 'SUPER_ADMIN') {
    return (
      <div className="min-h-screen bg-[#121316] text-white flex items-center justify-center px-4">
        <div className="flex items-center gap-3 rounded-xl border border-neutral-800 bg-[#141519] px-5 py-3.5 text-sm text-neutral-300">
          <Loader2 className="h-4 w-4 animate-spin text-blue-400" />
          <span>Verifying Super Admin permissions...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-[#121316] text-white flex flex-col items-center justify-center px-4 py-8">
      <div className="w-full max-w-[740px] flex items-center justify-between mb-4 text-xs text-neutral-400">
        <Link
          to="/admin/dashboard"
          className="inline-flex items-center gap-1.5 hover:text-white transition-colors"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          Back to Super Admin Dashboard
        </Link>
        <div className="flex items-center gap-4">
          <Link to="/admin/users" className="hover:text-white transition-colors">
            User &amp; Role Management
          </Link>
          <Link to="/admin/audit-logs" className="hover:text-white transition-colors">
            Audit Logs
          </Link>
        </div>
      </div>

      <div className="w-full max-w-[740px] rounded-xl border border-neutral-800 bg-[#141519] px-5 py-6 sm:px-7 sm:py-7">
        <div className="flex flex-col items-center">
          {tiers.map((tier, index) => {
            const visual = TIER_VISUALS[tier.role] || {
              bgColor: '#263B68',
              Icon: ShieldCheck,
            };
            const Icon = visual.Icon;
            return (
              <div key={tier.role} className="w-full flex flex-col items-center">
                <div
                  style={{ backgroundColor: visual.bgColor }}
                  className="w-full rounded-xl px-6 py-5 text-center"
                >
                  <div className="flex flex-col items-center justify-center">
                    <Icon className="w-5 h-5 text-white/95 mb-2" strokeWidth={1.8} />
                    <h2 className="text-[22px] leading-tight font-bold tracking-tight text-white">
                      {tier.title}
                    </h2>
                    <p className="mt-1 text-[13px] font-normal text-white/90">
                      {tier.subtitle}
                    </p>
                  </div>
                </div>

                {index < tiers.length - 1 && (
                  <div className="py-1.5 flex items-center justify-center" aria-hidden="true">
                    <ArrowDown className="w-4 h-4 text-neutral-400" strokeWidth={1.75} />
                  </div>
                )}
              </div>
            );
          })}
        </div>

        <p className="mt-4 text-center text-xs text-neutral-400">
          Recommended logical hierarchy. Each role gets separate permissions and dashboards.
        </p>
      </div>
    </div>
  );
}
