import React, { useEffect, useState } from 'react';
import { Radio, CheckCircle2, Calendar, Printer, Sheet, Package, AlertTriangle } from 'lucide-react';
import type { Company, ScanRecord } from '../types';
import { subscribeLiveScans } from '../services/firebase';

interface LiveScanFeedProps {
  company: Company;
}

export const LiveScanFeed: React.FC<LiveScanFeedProps> = ({ company }) => {
  const [scans, setScans] = useState<ScanRecord[]>([]);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    setErrorMsg(null);
    const unsubscribe = subscribeLiveScans(
      company.code,
      (records) => {
        setScans(records);
      },
      (err) => {
        setErrorMsg(`Live Feed Subscription Error: ${err.message || 'Permission Denied'}`);
      }
    );

    return () => unsubscribe();
  }, [company.code]);

  const totalScans = scans.length;
  const printedCount = scans.filter((s) => s.printed).length;
  const syncedCount = scans.filter((s) => s.syncedToSheets).length;

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-[#131B24] border border-slate-800 rounded-2xl p-6">
        <div>
          <div className="flex items-center gap-2">
            <Radio className="w-5 h-5 text-emerald-400 animate-pulse" />
            <h2 className="text-xl font-bold text-white">Live Kitchen Scan Stream</h2>
          </div>
          <p className="text-xs text-slate-400 mt-1">
            Real-time delivery barcode scans for <span className="text-teal-300 font-bold">{company.name} ({company.code})</span>
          </p>
        </div>

        {/* Telemetry Metrics */}
        <div className="flex items-center gap-3">
          <div className="bg-[#0D141B] border border-slate-800 rounded-xl px-4 py-2 text-center">
            <div className="text-[10px] text-slate-400 font-semibold uppercase">Total Scans</div>
            <div className="text-lg font-extrabold text-white font-mono">{totalScans}</div>
          </div>
          <div className="bg-[#0D141B] border border-slate-800 rounded-xl px-4 py-2 text-center">
            <div className="text-[10px] text-slate-400 font-semibold uppercase">Labels Printed</div>
            <div className="text-lg font-extrabold text-teal-400 font-mono">{printedCount}</div>
          </div>
          <div className="bg-[#0D141B] border border-slate-800 rounded-xl px-4 py-2 text-center">
            <div className="text-[10px] text-slate-400 font-semibold uppercase">Synced to Sheet</div>
            <div className="text-lg font-extrabold text-emerald-400 font-mono">{syncedCount}</div>
          </div>
        </div>
      </div>

      {errorMsg && (
        <div className="p-4 bg-rose-500/10 border border-rose-500/30 rounded-2xl text-rose-300 text-sm font-medium flex items-center gap-3 shadow-lg">
          <AlertTriangle className="w-5 h-5 text-rose-400 flex-shrink-0" />
          <span>{errorMsg}</span>
        </div>
      )}

      {/* Stream Cards */}
      {scans.length === 0 ? (
        <div className="bg-[#131B24] border border-slate-800 rounded-2xl p-12 text-center text-slate-400 space-y-3">
          <Package className="w-12 h-12 text-slate-600 mx-auto" />
          <div className="text-base font-bold text-slate-300">No Scans Logged Yet</div>
          <p className="text-xs text-slate-500 max-w-sm mx-auto">
            Scans logged on mobile barcode scanners in <span className="text-teal-400">{company.name}</span> will stream live to this feed.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {scans.map((scan) => (
            <div
              key={scan.id}
              className="bg-[#131B24] border border-slate-800 hover:border-slate-700 rounded-xl p-4 transition-all flex flex-col sm:flex-row sm:items-center justify-between gap-4"
            >
              <div className="flex items-start gap-3.5">
                <div className="w-10 h-10 rounded-xl bg-teal-500/10 border border-teal-500/20 text-teal-400 flex items-center justify-center flex-shrink-0 mt-0.5">
                  <Package className="w-5 h-5" />
                </div>

                <div className="space-y-1">
                  <div className="flex items-center gap-2">
                    <span className="font-bold text-white text-sm">{scan.itemName}</span>
                    <span className="text-[10px] font-mono font-bold px-2 py-0.5 rounded-md bg-slate-800 text-slate-300">
                      {scan.category}
                    </span>
                    {scan.isAudit && (
                      <span className="text-[10px] font-mono font-bold px-2 py-0.5 rounded-md bg-amber-500/10 text-amber-400 border border-amber-500/20">
                        AUDIT SCAN
                      </span>
                    )}
                  </div>

                  <div className="flex flex-wrap items-center gap-4 text-xs text-slate-400 font-mono">
                    <span>UPC: <strong className="text-slate-200">{scan.syscoUpc}</strong></span>
                    <span>Qty: <strong className="text-slate-200">{scan.onHandAmount} {scan.unit}</strong></span>
                    {scan.receivedBy && (
                      <span>Staff: <strong className="text-teal-300">{scan.receivedBy}</strong></span>
                    )}
                  </div>
                </div>
              </div>

              {/* Status Badges & Dates */}
              <div className="flex flex-wrap items-center gap-3 text-xs border-t sm:border-t-0 border-slate-800 pt-3 sm:pt-0">
                <div className="flex items-center gap-1.5 text-slate-400 font-mono">
                  <Calendar className="w-3.5 h-3.5 text-slate-500" />
                  <span>Delivered: {scan.deliveryDate}</span>
                </div>

                <div className="flex items-center gap-2">
                  <span
                    className={`flex items-center gap-1 px-2.5 py-1 rounded-lg font-mono text-[11px] font-semibold border ${
                      scan.printed
                        ? 'bg-teal-500/10 text-teal-300 border-teal-500/30'
                        : 'bg-slate-800 text-slate-400 border-slate-700'
                    }`}
                  >
                    <Printer className="w-3 h-3" />
                    {scan.printed ? 'Printed' : 'Unprinted'}
                  </span>

                  <span
                    className={`flex items-center gap-1 px-2.5 py-1 rounded-lg font-mono text-[11px] font-semibold border ${
                      scan.syncedToSheets
                        ? 'bg-emerald-500/10 text-emerald-300 border-emerald-500/30'
                        : 'bg-slate-800 text-slate-400 border-slate-700'
                    }`}
                  >
                    {scan.syncedToSheets ? <CheckCircle2 className="w-3 h-3" /> : <Sheet className="w-3 h-3" />}
                    {scan.syncedToSheets ? 'Synced' : 'Pending'}
                  </span>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
