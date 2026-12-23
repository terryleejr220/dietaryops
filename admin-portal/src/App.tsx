import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { 
  Building2, 
  Users, 
  Radio, 
  Sheet, 
  ExternalLink, 
  RefreshCw,
  QrCode,
  LogOut,
  AlertTriangle
} from 'lucide-react';
import type { Company, StaffUser } from './types';
import { 
  auth,
  onAuthStateChanged,
  signOutAdmin,
  fetchCompanies,
  saveCompany, 
  deleteCompany, 
  fetchStaffUsers, 
  saveStaffUser, 
  deleteStaffUser
} from './services/firebase';
import type { FirebaseUser } from './services/firebase';
import { CompanyManager } from './components/CompanyManager';
import { StaffRoster } from './components/StaffRoster';
import { LiveScanFeed } from './components/LiveScanFeed';
import { LoginScreen } from './components/LoginScreen';

type NavTab = 'COMPANIES' | 'STAFF' | 'LIVE_FEED' | 'SHEETS_SYNC';

export const App: React.FC = () => {
  const [authUser, setAuthUser] = useState<FirebaseUser | null>(null);
  const [authChecking, setAuthChecking] = useState<boolean>(true);
  const [activeTab, setActiveTab] = useState<NavTab>('STAFF');
  const [companies, setCompanies] = useState<Company[]>([]);
  const [selectedCompanyCode, setSelectedCompanyCode] = useState<string | null>(null);
  const [staffUsers, setStaffUsers] = useState<StaffUser[]>([]);
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [isRefreshing, setIsRefreshing] = useState<boolean>(false);
  const [errorBanner, setErrorBanner] = useState<string | null>(null);

  const selectedCompany = useMemo(
    () => (selectedCompanyCode ? companies.find(c => c.code === selectedCompanyCode) ?? null : null),
    [companies, selectedCompanyCode]
  );

  const loadData = useCallback(async () => {
    setIsLoading(true);
    setErrorBanner(null);
    try {
      const comps = await fetchCompanies();
      setCompanies(comps);
      if (comps.length > 0) {
        const current = selectedCompanyCode
          ? (comps.find(c => c.code === selectedCompanyCode) || comps[0])
          : comps[0];
        if (current.code !== selectedCompanyCode) {
          setSelectedCompanyCode(current.code);
        }
        const users = await fetchStaffUsers(current.code);
        setStaffUsers(users);
      } else {
        setSelectedCompanyCode(null);
        setStaffUsers([]);
      }
    } catch (err: any) {
      console.error("Firestore read error:", err);
      setErrorBanner(`Firestore Read Failed: ${err?.message || 'Permission denied or network connection issue.'}`);
    } finally {
      setIsLoading(false);
    }
  }, [selectedCompanyCode]);

  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, (user) => {
      setAuthUser(user);
      setAuthChecking(false);
    });
    return () => unsubscribe();
  }, []);

  useEffect(() => {
    if (authUser) {
      loadData();
    }
  }, [authUser, loadData]);

  const handleSelectCompany = async (comp: Company) => {
    setSelectedCompanyCode(comp.code);
    setIsRefreshing(true);
    setErrorBanner(null);
    try {
      const users = await fetchStaffUsers(comp.code);
      setStaffUsers(users);
    } catch (err: any) {
      console.error("Error fetching staff users:", err);
      setErrorBanner(`Failed to load staff for facility ${comp.code}: ${err?.message || 'Access Denied'}`);
    } finally {
      setIsRefreshing(false);
    }
  };

  const handleSaveCompany = async (company: Company) => {
    setErrorBanner(null);
    try {
      await saveCompany(company);
      await loadData();
    } catch (err: any) {
      console.error("Save company error:", err);
      setErrorBanner(`Failed to save facility '${company.name}': ${err?.message || 'Permission Denied'}`);
    }
  };

  const handleDeleteCompany = async (code: string) => {
    setErrorBanner(null);
    try {
      await deleteCompany(code);
      await loadData();
    } catch (err: any) {
      console.error("Delete company error:", err);
      setErrorBanner(`Failed to delete facility code '${code}': ${err?.message || 'Permission Denied'}`);
    }
  };

  const handleSaveUser = async (user: StaffUser) => {
    if (!selectedCompany) return;
    setErrorBanner(null);
    try {
      await saveStaffUser(selectedCompany.code, user);
      const users = await fetchStaffUsers(selectedCompany.code);
      setStaffUsers(users);
    } catch (err: any) {
      console.error("Save staff user error:", err);
      setErrorBanner(`Failed to save staff user '${user.displayName}': ${err?.message || 'Permission Denied'}`);
    }
  };

  const handleDeleteUser = async (empId: string) => {
    if (!selectedCompany) return;
    setErrorBanner(null);
    try {
      await deleteStaffUser(selectedCompany.code, empId);
      const users = await fetchStaffUsers(selectedCompany.code);
      setStaffUsers(users);
    } catch (err: any) {
      console.error("Delete staff user error:", err);
      setErrorBanner(`Failed to delete staff user '${empId}': ${err?.message || 'Permission Denied'}`);
    }
  };

  if (authChecking) {
    return (
      <div className="min-h-screen bg-[#0A1016] text-white flex items-center justify-center">
        <div className="flex flex-col items-center gap-4">
          <QrCode className="w-12 h-12 text-teal-500 animate-pulse" />
          <p className="text-slate-400 font-mono text-sm">Verifying Administrator Session...</p>
        </div>
      </div>
    );
  }

  if (!authUser) {
    return <LoginScreen />;
  }

  return (
    <div className="min-h-screen bg-[#0A1016] text-slate-100 flex flex-col font-sans">
      {/* Top Navigation Bar */}
      <header className="bg-[#101720]/90 backdrop-blur-md border-b border-slate-800/80 sticky top-0 z-40">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
          {/* Logo & Brand */}
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-teal-600 via-cyan-600 to-teal-400 flex items-center justify-center shadow-lg shadow-teal-500/20 text-white font-bold">
              <QrCode className="w-5 h-5" />
            </div>
            <div>
              <div className="text-base font-extrabold text-white flex items-center gap-2">
                DietaryOps Manager
                <span className="text-[10px] px-2 py-0.5 rounded-full bg-teal-500/15 text-teal-300 font-mono font-semibold border border-teal-500/30">
                  ADMIN DASHBOARD
                </span>
              </div>
              <div className="text-[11px] text-slate-400 font-mono">
                {authUser.email}
              </div>
            </div>
          </div>

          {/* Active Store Context Selector & Logout */}
          <div className="flex items-center gap-3">
            {selectedCompany && (
              <div className="hidden sm:flex items-center gap-2 bg-[#0D141B] border border-slate-800 rounded-xl px-3 py-1.5 text-xs">
                <span className="text-slate-400">Facility:</span>
                <select
                  value={selectedCompany.code}
                  onChange={(e) => {
                    const found = companies.find(c => c.code === e.target.value);
                    if (found) handleSelectCompany(found);
                  }}
                  className="bg-transparent text-teal-300 font-bold focus:outline-none cursor-pointer"
                >
                  {companies.map(c => (
                    <option key={c.code} value={c.code} className="bg-[#131B24] text-white">
                      {c.name} ({c.code})
                    </option>
                  ))}
                </select>
              </div>
            )}

            <button
              onClick={() => loadData()}
              disabled={isRefreshing}
              className="p-2 rounded-xl bg-[#0D141B] hover:bg-slate-800 border border-slate-800 text-slate-300 hover:text-white transition-colors cursor-pointer"
              title="Refresh Data"
            >
              <RefreshCw className={`w-4 h-4 ${isRefreshing ? 'animate-spin text-teal-400' : ''}`} />
            </button>

            <button
              onClick={() => signOutAdmin()}
              className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-rose-500/10 hover:bg-rose-500/20 text-rose-300 border border-rose-500/30 text-xs font-bold transition-all cursor-pointer"
              title="Sign Out"
            >
              <LogOut className="w-3.5 h-3.5" />
              Sign Out
            </button>
          </div>
        </div>

        {/* Tab Navigation */}
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex items-center gap-2 -mb-px">
          <button
            onClick={() => setActiveTab('STAFF')}
            className={`flex items-center gap-2 px-4 py-3 text-sm font-semibold border-b-2 transition-all cursor-pointer ${
              activeTab === 'STAFF'
                ? 'border-teal-500 text-teal-400 bg-teal-500/5'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <Users className="w-4 h-4" />
            Staff & Badges
            {selectedCompany && (
              <span className="text-xs px-1.5 py-0.2 rounded-full bg-slate-800 text-slate-400">
                {staffUsers.length}
              </span>
            )}
          </button>

          <button
            onClick={() => setActiveTab('COMPANIES')}
            className={`flex items-center gap-2 px-4 py-3 text-sm font-semibold border-b-2 transition-all cursor-pointer ${
              activeTab === 'COMPANIES'
                ? 'border-teal-500 text-teal-400 bg-teal-500/5'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <Building2 className="w-4 h-4" />
            Facilities & Setup QR
            <span className="text-xs px-1.5 py-0.2 rounded-full bg-slate-800 text-slate-400">
              {companies.length}
            </span>
          </button>

          <button
            onClick={() => setActiveTab('LIVE_FEED')}
            className={`flex items-center gap-2 px-4 py-3 text-sm font-semibold border-b-2 transition-all cursor-pointer ${
              activeTab === 'LIVE_FEED'
                ? 'border-teal-500 text-teal-400 bg-teal-500/5'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <Radio className="w-4 h-4 text-emerald-400 animate-pulse" />
            Live Kitchen Feed
          </button>

          <button
            onClick={() => setActiveTab('SHEETS_SYNC')}
            className={`flex items-center gap-2 px-4 py-3 text-sm font-semibold border-b-2 transition-all cursor-pointer ${
              activeTab === 'SHEETS_SYNC'
                ? 'border-teal-500 text-teal-400 bg-teal-500/5'
                : 'border-transparent text-slate-400 hover:text-slate-200'
            }`}
          >
            <Sheet className="w-4 h-4 text-emerald-400" />
            Dedicated Spreadsheets
          </button>
        </div>
      </header>

      {/* Main Content Body */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-6">
        {errorBanner && (
          <div className="mb-6 p-4 bg-rose-500/10 border border-rose-500/30 rounded-2xl text-rose-300 text-sm font-medium flex items-center justify-between shadow-lg">
            <div className="flex items-center gap-3">
              <AlertTriangle className="w-5 h-5 text-rose-400 flex-shrink-0" />
              <span>{errorBanner}</span>
            </div>
            <button
              onClick={() => setErrorBanner(null)}
              className="text-xs font-bold px-3 py-1 bg-rose-500/20 hover:bg-rose-500/30 text-rose-200 rounded-lg transition-colors cursor-pointer"
            >
              Dismiss
            </button>
          </div>
        )}

        {isLoading ? (
          <div className="flex flex-col items-center justify-center py-20 text-slate-400">
            <RefreshCw className="w-8 h-8 animate-spin text-teal-400 mb-3" />
            <p className="text-sm font-mono">Loading data from Firestore...</p>
          </div>
        ) : (
          <>
            {activeTab === 'STAFF' && selectedCompany && (
              <StaffRoster
                company={selectedCompany}
                users={staffUsers}
                onSaveUser={handleSaveUser}
                onDeleteUser={handleDeleteUser}
              />
            )}

            {activeTab === 'COMPANIES' && (
              <CompanyManager
                companies={companies}
                selectedCompany={selectedCompany}
                onSelectCompany={(c) => {
                  handleSelectCompany(c);
                  setActiveTab('STAFF');
                }}
                onSaveCompany={handleSaveCompany}
                onDeleteCompany={handleDeleteCompany}
              />
            )}

            {activeTab === 'LIVE_FEED' && selectedCompany && (
              <LiveScanFeed company={selectedCompany} />
            )}

            {activeTab === 'SHEETS_SYNC' && selectedCompany && (
              <div className="space-y-6">
                <div>
                  <h2 className="text-xl font-bold text-white flex items-center gap-2">
                    <Sheet className="w-5 h-5 text-emerald-400" />
                    Dedicated Google Spreadsheets Routing
                  </h2>
                  <p className="text-xs text-slate-400">
                    Each company is isolated to its own Google Spreadsheet document and department tabs.
                  </p>
                </div>

                <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
                  {companies.map((comp) => (
                    <div
                      key={comp.code}
                      className="bg-[#131B24] border border-slate-800 rounded-2xl p-5 space-y-4"
                    >
                      <div className="flex items-center justify-between border-b border-slate-800 pb-3">
                        <div>
                          <div className="text-base font-bold text-white">{comp.name}</div>
                          <div className="text-xs font-mono text-teal-400">FACILITY CODE: {comp.code}</div>
                        </div>
                        {comp.spreadsheetId && (
                          <a
                            href={`https://docs.google.com/spreadsheets/d/${comp.spreadsheetId}/edit`}
                            target="_blank"
                            rel="noreferrer"
                            className="flex items-center gap-1.5 px-3 py-1 rounded-xl text-xs font-bold bg-emerald-500/10 text-emerald-400 border border-emerald-500/30 hover:bg-emerald-500/20 transition-all"
                          >
                            Open Sheet <ExternalLink className="w-3.5 h-3.5" />
                          </a>
                        )}
                      </div>

                      <div className="space-y-2 text-xs">
                        <div className="text-slate-400">Configured Department Tabs:</div>
                        <div className="grid grid-cols-2 gap-2">
                          {Object.entries(comp.departmentTabs || {}).map(([dept, tab]) => (
                            <div key={dept} className="bg-[#0D141B] p-2.5 rounded-xl border border-slate-800">
                              <div className="text-slate-400 font-semibold">{dept}</div>
                              <div className="text-emerald-400 font-mono font-medium">{tab}</div>
                            </div>
                          ))}
                        </div>
                      </div>

                      <div className="bg-[#0D141B] p-3 rounded-xl border border-slate-800 text-[11px] font-mono text-slate-400 break-all">
                        <span className="text-slate-500">ID: </span>{comp.spreadsheetId || "No sheet linked"}
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </>
        )}
      </main>
    </div>
  );
};

export default App;
