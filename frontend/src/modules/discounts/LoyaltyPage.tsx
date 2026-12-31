import React, { useEffect, useState, useCallback } from 'react';
import { Sparkles, Plus, Trash2 } from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useAuth } from '../../hooks/useAuth';
import { useToast } from '../../components/Toast';
import type { LoyaltyRuleDto, DiscountHistoryDto, PageResponse } from '../../types';

export const LoyaltyPage: React.FC = () => {
  const { hasRole } = useAuth();
  const isOwner = hasRole('OWNER');
  const { showToast } = useToast();

  const [rules, setRules] = useState<LoyaltyRuleDto[]>([]);
  const [history, setHistory] = useState<DiscountHistoryDto[]>([]);

  const [name, setName] = useState('');
  const [minVisits, setMinVisits] = useState('1');
  const [maxVisits, setMaxVisits] = useState('');
  const [pct, setPct] = useState('10');
  const [priority, setPriority] = useState('1');

  const loadData = useCallback(async () => {
    try {
      const [rRes, hRes] = await Promise.all([
        api.get<LoyaltyRuleDto[]>('/loyalty-rules'),
        api.get<PageResponse<DiscountHistoryDto>>('/discount-history?page=0&size=25'),
      ]);
      setRules(rRes.data);
      setHistory(hRes.data.content);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load loyalty rules'), 'error');
    }
  }, [showToast]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreateRule = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post('/loyalty-rules', {
        name,
        minCompletedVisits: Number(minVisits),
        maxCompletedVisits: maxVisits ? Number(maxVisits) : null,
        discountPercentage: Number(pct),
        active: true,
        priority: Number(priority) || 1,
      });
      showToast('Loyalty rule created');
      setName('');
      loadData();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to create rule'), 'error');
    }
  };

  const toggleRule = async (r: LoyaltyRuleDto) => {
    try {
      await api.put(`/loyalty-rules/${r.id}`, {
        name: r.name,
        minCompletedVisits: r.minCompletedVisits,
        maxCompletedVisits: r.maxCompletedVisits ?? null,
        discountPercentage: r.discountPercentage,
        active: !r.active,
        validFrom: r.validFrom ?? null,
        validUntil: r.validUntil ?? null,
        priority: r.priority,
      });
      showToast(`${r.name} ${!r.active ? 'activated' : 'deactivated'}`);
      loadData();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to update rule'), 'error');
    }
  };

  const deleteRule = async (id: string) => {
    try {
      await api.delete(`/loyalty-rules/${id}`);
      showToast('Rule deleted');
      loadData();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to delete rule'), 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-serif font-bold text-maroon">Loyalty & Discount Engine</h1>
        <p className="text-sm text-gray-600">
          Owner-configurable visit-threshold discounts & audited manual overrides
        </p>
      </div>

      {isOwner && (
        <form
          onSubmit={handleCreateRule}
          className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic space-y-4"
        >
          <h2 className="text-xl font-serif font-bold text-maroon flex items-center gap-2">
            <Plus className="w-5 h-5 text-gold-dark" /> Create Loyalty Discount Rule
          </h2>
          <div className="grid grid-cols-1 sm:grid-cols-5 gap-3 text-sm">
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Rule Name (e.g. 2nd Visit 10%)"
              className="sm:col-span-2 px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="number"
              min="0"
              required
              value={minVisits}
              onChange={(e) => setMinVisits(e.target.value)}
              placeholder="Min Completed Visits"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="number"
              min="0"
              value={maxVisits}
              onChange={(e) => setMaxVisits(e.target.value)}
              placeholder="Max Visits (blank = onwards)"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="number"
              min="0"
              max="100"
              step="0.5"
              required
              value={pct}
              onChange={(e) => setPct(e.target.value)}
              placeholder="Discount %"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
          </div>
          <button
            type="submit"
            className="px-5 py-2.5 rounded-xl bg-maroon text-white text-sm font-semibold hover:bg-maroon-dark"
          >
            Save Loyalty Rule
          </button>
        </form>
      )}

      <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
        <h2 className="text-xl font-serif font-bold text-maroon mb-3 flex items-center gap-2">
          <Sparkles className="w-5 h-5 text-gold-dark" /> Configured Rules
        </h2>
        <table className="w-full text-xs text-left">
          <thead>
            <tr className="border-b border-gold/40 text-maroon uppercase">
              <th className="py-2">Rule Name</th>
              <th className="py-2">Completed Visits Range</th>
              <th className="py-2 text-right">Discount %</th>
              <th className="py-2">Status</th>
              {isOwner && <th className="py-2 text-right">Actions</th>}
            </tr>
          </thead>
          <tbody>
            {rules.map((r) => (
              <tr key={r.id} className="border-b border-ivory-dark/70">
                <td className="py-2.5 font-semibold text-maroon">{r.name}</td>
                <td className="py-2.5">
                  {r.minCompletedVisits}
                  {r.maxCompletedVisits !== null && r.maxCompletedVisits !== undefined
                    ? ` to ${r.maxCompletedVisits}`
                    : ' onwards'}
                </td>
                <td className="py-2.5 text-right font-bold text-teal-dark">{r.discountPercentage}%</td>
                <td className="py-2.5">
                  <span
                    className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                      r.active ? 'bg-teal/15 text-teal-dark' : 'bg-gray-200 text-gray-600'
                    }`}
                  >
                    {r.active ? 'ACTIVE' : 'INACTIVE'}
                  </span>
                </td>
                {isOwner && (
                  <td className="py-2.5 text-right space-x-2">
                    <button
                      type="button"
                      onClick={() => toggleRule(r)}
                      className="px-2.5 py-1 rounded-lg border border-gold/60 text-maroon font-semibold hover:bg-ivory"
                    >
                      {r.active ? 'Deactivate' : 'Activate'}
                    </button>
                    <button
                      type="button"
                      onClick={() => deleteRule(r.id)}
                      className="p-1.5 text-coral-dark hover:bg-coral/15 rounded-lg"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
        <h2 className="text-xl font-serif font-bold text-maroon mb-3">Discount & Override History</h2>
        <table className="w-full text-xs text-left">
          <thead>
            <tr className="border-b border-gold/40 text-maroon uppercase">
              <th className="py-2">Date</th>
              <th className="py-2 text-right">Eligible %</th>
              <th className="py-2 text-right">Applied %</th>
              <th className="py-2 text-right">Amount</th>
              <th className="py-2">Override?</th>
              <th className="py-2">Reason</th>
            </tr>
          </thead>
          <tbody>
            {history.map((h) => (
              <tr key={h.id} className="border-b border-ivory-dark/70">
                <td className="py-2">{new Date(h.createdAt).toLocaleString('en-IN')}</td>
                <td className="py-2 text-right">{h.originalDiscountPct}%</td>
                <td className="py-2 text-right font-bold">{h.finalDiscountPct}%</td>
                <td className="py-2 text-right font-semibold">{formatInr(h.discountAmount)}</td>
                <td className="py-2">{h.manualOverride ? 'MANUAL OVERRIDE' : 'Loyalty Rule'}</td>
                <td className="py-2 text-gray-600">{h.overrideReason || '-'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
