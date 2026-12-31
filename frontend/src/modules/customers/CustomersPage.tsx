import React, { useEffect, useState, useCallback } from 'react';
import { UserPlus, Search, History, MessageSquarePlus } from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useToast } from '../../components/Toast';
import { Modal } from '../../components/Modal';
import type { CustomerDto, PageResponse, SaleDto, ServiceTicketDto } from '../../types';

export const CustomersPage: React.FC = () => {
  const { showToast } = useToast();
  const [customers, setCustomers] = useState<CustomerDto[]>([]);
  const [search, setSearch] = useState('');
  const [createOpen, setCreateOpen] = useState(false);

  const [name, setName] = useState('');
  const [mobile, setMobile] = useState('');
  const [email, setEmail] = useState('');
  const [address, setAddress] = useState('');

  // History & Tickets Modal
  const [activeCustomer, setActiveCustomer] = useState<CustomerDto | null>(null);
  const [historySales, setHistorySales] = useState<SaleDto[]>([]);
  const [tickets, setTickets] = useState<ServiceTicketDto[]>([]);
  const [ticketSubject, setTicketSubject] = useState('');
  const [ticketDesc, setTicketDesc] = useState('');

  const loadCustomers = useCallback(async () => {
    try {
      const res = await api.get<PageResponse<CustomerDto>>(
        `/customers?page=0&size=50${search ? `&search=${encodeURIComponent(search)}` : ''}`
      );
      setCustomers(res.data.content);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load customers'), 'error');
    }
  }, [search, showToast]);

  useEffect(() => {
    loadCustomers();
  }, [loadCustomers]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post('/customers', {
        name,
        mobileNumber: mobile,
        email: email || null,
        address: address || null,
      });
      showToast('Customer registered');
      setCreateOpen(false);
      setName('');
      setMobile('');
      setEmail('');
      setAddress('');
      loadCustomers();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to register customer'), 'error');
    }
  };

  const openCustomerDetails = async (c: CustomerDto) => {
    setActiveCustomer(c);
    try {
      const [hRes, tRes] = await Promise.all([
        api.get<SaleDto[]>(`/customers/${c.id}/history`),
        api.get<ServiceTicketDto[]>(`/customers/${c.id}/tickets`),
      ]);
      setHistorySales(hRes.data);
      setTickets(tRes.data);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load customer history'), 'error');
    }
  };

  const handleCreateTicket = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeCustomer) return;
    try {
      await api.post(`/customers/${activeCustomer.id}/tickets`, {
        subject: ticketSubject,
        description: ticketDesc,
        priority: 'MEDIUM',
      });
      showToast('Service ticket recorded');
      setTicketSubject('');
      setTicketDesc('');
      const tRes = await api.get<ServiceTicketDto[]>(`/customers/${activeCustomer.id}/tickets`);
      setTickets(tRes.data);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to log ticket'), 'error');
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-serif font-bold text-maroon">Customers & CRM</h1>
          <p className="text-sm text-gray-600">
            Purchase history, loyalty visit tiers & service/alteration tickets
          </p>
        </div>
        <button
          type="button"
          onClick={() => setCreateOpen(true)}
          className="px-4 py-2.5 rounded-xl bg-maroon text-white text-sm font-semibold hover:bg-maroon-dark border border-gold flex items-center gap-2"
        >
          <UserPlus className="w-4 h-4 text-gold-light" /> Register Customer
        </button>
      </div>

      <div className="bg-white rounded-2xl border border-gold/40 p-4 shadow-ethnic">
        <div className="relative max-w-md">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-3" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by mobile number or name..."
            className="w-full pl-9 pr-3 py-2 rounded-xl border border-gold/50 text-sm"
          />
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
        <table className="w-full text-xs text-left">
          <thead>
            <tr className="border-b border-gold/40 text-maroon uppercase">
              <th className="py-2">Name</th>
              <th className="py-2">Mobile</th>
              <th className="py-2">Loyalty Tier</th>
              <th className="py-2 text-right">Completed Visits</th>
              <th className="py-2 text-right">Total Spent</th>
              <th className="py-2 text-right">Last Visit</th>
              <th className="py-2 text-right">CRM</th>
            </tr>
          </thead>
          <tbody>
            {customers.map((c) => (
              <tr key={c.id} className="border-b border-ivory-dark/70">
                <td className="py-2.5 font-semibold text-maroon">{c.name}</td>
                <td className="py-2.5 font-mono">{c.mobileNumber}</td>
                <td className="py-2.5">
                  <span className="px-2 py-0.5 rounded-full bg-gold/25 text-maroon font-semibold">
                    {c.tierLabel || 'New Guest'}
                  </span>
                </td>
                <td className="py-2.5 text-right font-bold">{c.completedVisits}</td>
                <td className="py-2.5 text-right font-bold text-teal-dark">
                  {formatInr(c.totalAmountSpent)}
                </td>
                <td className="py-2.5 text-right text-gray-500">
                  {c.lastVisitDate ? new Date(c.lastVisitDate).toLocaleDateString('en-IN') : '-'}
                </td>
                <td className="py-2.5 text-right">
                  <button
                    type="button"
                    onClick={() => openCustomerDetails(c)}
                    className="px-3 py-1 rounded-lg bg-ivory text-maroon font-semibold border border-gold/60 hover:bg-gold/25 inline-flex items-center gap-1"
                  >
                    <History className="w-3 h-3" /> History & Tickets
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Register Customer"
        maxWidth="max-w-md"
      >
        <form onSubmit={handleCreate} className="space-y-3 text-sm">
          <input
            type="text"
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Full Name *"
            className="w-full px-3 py-2 rounded-xl border border-gold/50"
          />
          <input
            type="text"
            required
            value={mobile}
            onChange={(e) => setMobile(e.target.value)}
            placeholder="Mobile Number *"
            className="w-full px-3 py-2 rounded-xl border border-gold/50"
          />
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="Email"
            className="w-full px-3 py-2 rounded-xl border border-gold/50"
          />
          <textarea
            value={address}
            onChange={(e) => setAddress(e.target.value)}
            placeholder="Address"
            className="w-full px-3 py-2 rounded-xl border border-gold/50"
            rows={2}
          />
          <button
            type="submit"
            className="w-full py-2.5 rounded-xl bg-maroon text-white font-semibold hover:bg-maroon-dark"
          >
            Save Customer
          </button>
        </form>
      </Modal>

      <Modal
        open={Boolean(activeCustomer)}
        onClose={() => setActiveCustomer(null)}
        title={`${activeCustomer?.name || ''} (${activeCustomer?.mobileNumber || ''})`}
        subtitle={`Visits: ${activeCustomer?.completedVisits || 0} • Total Spent: ${formatInr(
          activeCustomer?.totalAmountSpent
        )}`}
        maxWidth="max-w-3xl"
      >
        <div className="space-y-6 text-xs">
          <div>
            <h4 className="font-bold text-sm text-maroon mb-2">Purchase History</h4>
            {historySales.length === 0 ? (
              <p className="text-gray-400">No invoices yet.</p>
            ) : (
              <table className="w-full text-left border-collapse">
                <thead>
                  <tr className="border-b border-gold/40 text-maroon">
                    <th className="py-1.5">Invoice #</th>
                    <th className="py-1.5">Date</th>
                    <th className="py-1.5">Status</th>
                    <th className="py-1.5 text-right">Net Amount</th>
                  </tr>
                </thead>
                <tbody>
                  {historySales.map((s) => (
                    <tr key={s.id} className="border-b border-ivory-dark">
                      <td className="py-1.5 font-semibold">{s.invoiceNumber}</td>
                      <td className="py-1.5">{new Date(s.saleDate).toLocaleDateString('en-IN')}</td>
                      <td className="py-1.5">{s.status}</td>
                      <td className="py-1.5 text-right font-bold">{formatInr(s.netPayableAmount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>

          <div className="pt-4 border-t border-gold/30 space-y-3">
            <h4 className="font-bold text-sm text-maroon flex items-center gap-1.5">
              <MessageSquarePlus className="w-4 h-4 text-teal" /> Complaints & Service Tickets
            </h4>
            <form onSubmit={handleCreateTicket} className="grid grid-cols-1 sm:grid-cols-3 gap-2">
              <input
                type="text"
                required
                value={ticketSubject}
                onChange={(e) => setTicketSubject(e.target.value)}
                placeholder="Subject (e.g. Blouse alteration)"
                className="px-3 py-2 rounded-lg border border-gold/50"
              />
              <input
                type="text"
                required
                value={ticketDesc}
                onChange={(e) => setTicketDesc(e.target.value)}
                placeholder="Details..."
                className="px-3 py-2 rounded-lg border border-gold/50"
              />
              <button
                type="submit"
                className="px-3 py-2 rounded-lg bg-teal text-white font-semibold hover:bg-teal-dark"
              >
                Log Ticket
              </button>
            </form>
            <div className="space-y-2">
              {tickets.map((t) => (
                <div key={t.id} className="p-2.5 rounded-xl bg-ivory/60 border border-gold/40">
                  <div className="flex justify-between font-semibold text-maroon">
                    <span>
                      {t.ticketNumber}: {t.subject}
                    </span>
                    <span className="uppercase text-[10px]">{t.status}</span>
                  </div>
                  <p className="text-gray-600 mt-0.5">{t.description}</p>
                </div>
              ))}
            </div>
          </div>
        </div>
      </Modal>
    </div>
  );
};
