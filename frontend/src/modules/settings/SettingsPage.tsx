import React, { useEffect, useState, useCallback } from 'react';
import { Settings, Users, ShieldCheck, Percent } from 'lucide-react';
import { api, getErrorMessage } from '../../services/api';
import { useStoreSettings } from '../../hooks/useStoreSettings';
import { useToast } from '../../components/Toast';
import type {
  StoreSettingsDto,
  TaxConfigurationDto,
  EmployeeDto,
  AuditLogDto,
  PageResponse,
  UserRole,
} from '../../types';

export const SettingsPage: React.FC = () => {
  const { settings, reloadSettings } = useStoreSettings();
  const { showToast } = useToast();
  const [tab, setTab] = useState<'STORE' | 'GST' | 'EMPLOYEES' | 'AUDIT'>('STORE');

  const [form, setForm] = useState<StoreSettingsDto | null>(null);
  const [taxes, setTaxes] = useState<TaxConfigurationDto[]>([]);
  const [employees, setEmployees] = useState<EmployeeDto[]>([]);
  const [audits, setAudits] = useState<AuditLogDto[]>([]);

  // New Employee
  const [empUsername, setEmpUsername] = useState('');
  const [empName, setEmpName] = useState('');
  const [empPass, setEmpPass] = useState('');
  const [empRole, setEmpRole] = useState<UserRole>('CASHIER');

  useEffect(() => {
    if (settings) setForm(settings);
  }, [settings]);

  const loadAdminData = useCallback(async () => {
    try {
      const [tRes, eRes, aRes] = await Promise.all([
        api.get<TaxConfigurationDto[]>('/tax-configurations'),
        api.get<EmployeeDto[]>('/users'),
        api.get<PageResponse<AuditLogDto>>('/audit-logs?page=0&size=50'),
      ]);
      setTaxes(tRes.data);
      setEmployees(eRes.data);
      setAudits(aRes.data.content);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load admin settings'), 'error');
    }
  }, [showToast]);

  useEffect(() => {
    loadAdminData();
  }, [loadAdminData]);

  const handleSaveSettings = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!form) return;
    try {
      await api.put('/store/settings', form);
      await reloadSettings();
      showToast('Store & GST settings updated');
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to save settings'), 'error');
    }
  };

  const handleCreateEmployee = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post('/users', {
        username: empUsername,
        fullName: empName,
        password: empPass,
        role: empRole,
      });
      showToast(`Employee ${empUsername} created`);
      setEmpUsername('');
      setEmpName('');
      setEmpPass('');
      loadAdminData();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to create employee'), 'error');
    }
  };

  const toggleEmployeeStatus = async (emp: EmployeeDto) => {
    try {
      await api.patch(`/users/${emp.id}/status`, { active: !emp.active });
      showToast(`${emp.username} ${!emp.active ? 'activated' : 'deactivated'}`);
      loadAdminData();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to update status'), 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-serif font-bold text-maroon">Settings & Administration</h1>
        <p className="text-sm text-gray-600">
          Configure store branding, GST slabs, staff accounts, and view security audit trails
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        {[
          { key: 'STORE', label: 'Store & Policies', icon: <Settings className="w-4 h-4" /> },
          { key: 'GST', label: 'GST & Tax Slabs', icon: <Percent className="w-4 h-4" /> },
          { key: 'EMPLOYEES', label: 'Employees & Roles', icon: <Users className="w-4 h-4" /> },
          { key: 'AUDIT', label: 'Audit Logs', icon: <ShieldCheck className="w-4 h-4" /> },
        ].map((t) => (
          <button
            key={t.key}
            type="button"
            onClick={() => setTab(t.key as typeof tab)}
            className={`px-4 py-2 rounded-xl text-sm font-semibold border flex items-center gap-2 ${
              tab === t.key
                ? 'bg-maroon text-white border-maroon'
                : 'bg-white text-maroon border-gold/50'
            }`}
          >
            {t.icon} {t.label}
          </button>
        ))}
      </div>

      {tab === 'STORE' && form && (
        <form
          onSubmit={handleSaveSettings}
          className="bg-white rounded-2xl border border-gold/50 p-6 shadow-ethnic space-y-4 text-sm"
        >
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Shop Name *</label>
              <input
                type="text"
                required
                value={form.shopName}
                onChange={(e) => setForm({ ...form, shopName: e.target.value })}
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Tagline</label>
              <input
                type="text"
                value={form.tagline || ''}
                onChange={(e) => setForm({ ...form, tagline: e.target.value })}
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Phone</label>
              <input
                type="text"
                value={form.phone || ''}
                onChange={(e) => setForm({ ...form, phone: e.target.value })}
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Invoice Prefix</label>
              <input
                type="text"
                required
                value={form.invoicePrefix}
                onChange={(e) => setForm({ ...form, invoicePrefix: e.target.value })}
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Showroom Address</label>
            <textarea
              value={form.address || ''}
              onChange={(e) => setForm({ ...form, address: e.target.value })}
              className="w-full px-3 py-2 rounded-xl border border-gold/50"
              rows={2}
            />
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-4 pt-2 border-t border-ivory-dark">
            <label className="flex items-center gap-2 font-semibold text-maroon">
              <input
                type="checkbox"
                checked={form.gstEnabled}
                onChange={(e) => setForm({ ...form, gstEnabled: e.target.checked })}
              />
              <span>Enable GST Billing</span>
            </label>
            <label className="flex items-center gap-2 font-semibold text-maroon">
              <input
                type="checkbox"
                checked={form.allowAnonymousBilling}
                onChange={(e) => setForm({ ...form, allowAnonymousBilling: e.target.checked })}
              />
              <span>Allow Walk-in Billing</span>
            </label>
            <label className="flex items-center gap-2 font-semibold text-maroon">
              <input
                type="checkbox"
                checked={form.creditPaymentEnabled}
                onChange={(e) => setForm({ ...form, creditPaymentEnabled: e.target.checked })}
              />
              <span>Enable CREDIT Payments</span>
            </label>
          </div>

          {form.gstEnabled && (
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <input
                type="text"
                required
                value={form.gstin || ''}
                onChange={(e) => setForm({ ...form, gstin: e.target.value })}
                placeholder="GSTIN *"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="text"
                value={form.stateCode || ''}
                onChange={(e) => setForm({ ...form, stateCode: e.target.value })}
                placeholder="State Code (e.g. 27)"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <select
                value={form.defaultPricingMode}
                onChange={(e) =>
                  setForm({
                    ...form,
                    defaultPricingMode: e.target.value as 'INCLUSIVE' | 'EXCLUSIVE',
                  })
                }
                className="px-3 py-2 rounded-xl border border-gold/50 bg-white"
              >
                <option value="INCLUSIVE">GST Inclusive Pricing</option>
                <option value="EXCLUSIVE">GST Exclusive Pricing</option>
              </select>
            </div>
          )}

          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Return / Exchange Policy</label>
            <textarea
              value={form.returnPolicy || ''}
              onChange={(e) => setForm({ ...form, returnPolicy: e.target.value })}
              className="w-full px-3 py-2 rounded-xl border border-gold/50"
              rows={2}
            />
          </div>

          <button
            type="submit"
            className="px-6 py-2.5 rounded-xl bg-maroon text-white font-semibold hover:bg-maroon-dark"
          >
            Save Store Settings
          </button>
        </form>
      )}

      {tab === 'GST' && (
        <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
          <h2 className="text-xl font-serif font-bold text-maroon mb-3">Configured Tax Slabs</h2>
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-gold/40 text-maroon uppercase">
                <th className="py-2">Name</th>
                <th className="py-2">HSN</th>
                <th className="py-2 text-right">GST Rate</th>
                <th className="py-2">Exempt</th>
                <th className="py-2">Effective From</th>
              </tr>
            </thead>
            <tbody>
              {taxes.map((t) => (
                <tr key={t.id} className="border-b border-ivory-dark/70">
                  <td className="py-2.5 font-semibold">{t.name}</td>
                  <td className="py-2.5 font-mono">{t.hsnCode || '-'}</td>
                  <td className="py-2.5 text-right font-bold">{t.gstRate}%</td>
                  <td className="py-2.5">{t.taxExempt ? 'Yes' : 'No'}</td>
                  <td className="py-2.5">{t.effectiveFrom}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'EMPLOYEES' && (
        <div className="space-y-4">
          <form
            onSubmit={handleCreateEmployee}
            className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic grid grid-cols-1 sm:grid-cols-5 gap-3 text-sm"
          >
            <input
              type="text"
              required
              value={empUsername}
              onChange={(e) => setEmpUsername(e.target.value)}
              placeholder="Username *"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="text"
              required
              value={empName}
              onChange={(e) => setEmpName(e.target.value)}
              placeholder="Full Name *"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="password"
              required
              minLength={6}
              value={empPass}
              onChange={(e) => setEmpPass(e.target.value)}
              placeholder="Password *"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <select
              value={empRole}
              onChange={(e) => setEmpRole(e.target.value as UserRole)}
              className="px-3 py-2 rounded-xl border border-gold/50 bg-white"
            >
              <option value="CASHIER">CASHIER</option>
              <option value="MANAGER">MANAGER</option>
              <option value="OWNER">OWNER</option>
            </select>
            <button
              type="submit"
              className="px-4 py-2 rounded-xl bg-maroon text-white font-semibold hover:bg-maroon-dark"
            >
              Add Staff
            </button>
          </form>

          <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-gold/40 text-maroon uppercase">
                  <th className="py-2">Username</th>
                  <th className="py-2">Full Name</th>
                  <th className="py-2">Role</th>
                  <th className="py-2">Status</th>
                  <th className="py-2 text-right">Action</th>
                </tr>
              </thead>
              <tbody>
                {employees.map((emp) => (
                  <tr key={emp.id} className="border-b border-ivory-dark/70">
                    <td className="py-2.5 font-mono font-bold text-maroon">{emp.username}</td>
                    <td className="py-2.5">{emp.fullName}</td>
                    <td className="py-2.5 font-semibold">{emp.role}</td>
                    <td className="py-2.5">{emp.active ? 'Active' : 'Disabled'}</td>
                    <td className="py-2.5 text-right">
                      <button
                        type="button"
                        onClick={() => toggleEmployeeStatus(emp)}
                        className="px-3 py-1 rounded-lg border border-gold/60 text-maroon font-semibold hover:bg-ivory"
                      >
                        {emp.active ? 'Disable' : 'Activate'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {tab === 'AUDIT' && (
        <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-gold/40 text-maroon uppercase">
                <th className="py-2">Timestamp</th>
                <th className="py-2">User</th>
                <th className="py-2">Action</th>
                <th className="py-2">Entity</th>
                <th className="py-2">Details</th>
              </tr>
            </thead>
            <tbody>
              {audits.map((a) => (
                <tr key={a.id} className="border-b border-ivory-dark/70">
                  <td className="py-2 text-gray-500">{new Date(a.createdAt).toLocaleString('en-IN')}</td>
                  <td className="py-2 font-semibold">{a.username || 'SYSTEM'}</td>
                  <td className="py-2 font-mono text-maroon">{a.action}</td>
                  <td className="py-2">{a.entityType}</td>
                  <td className="py-2 text-gray-600 max-w-md truncate">{a.newValues || a.oldValues}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
