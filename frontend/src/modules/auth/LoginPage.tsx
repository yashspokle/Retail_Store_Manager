import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Lock, User, Sparkles } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { getErrorMessage } from '../../services/api';
import { PaisleyEmblem, ZariDivider } from '../../components/EthnicMotifs';

export const LoginPage: React.FC = () => {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const u = await login(username, password);
      navigate(u.role === 'CASHIER' ? '/billing' : '/dashboard');
    } catch (err) {
      setError(getErrorMessage(err, 'Invalid username or password'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen ethnic-paisley-bg flex items-center justify-center p-4">
      <div className="w-full max-w-md bg-white rounded-3xl border-2 border-gold shadow-2xl overflow-hidden">
        <div className="bg-maroon text-white px-8 py-7 text-center border-b-4 border-gold relative">
          <div className="flex justify-center mb-3">
            <PaisleyEmblem className="w-14 h-14" />
          </div>
          <h1 className="text-3xl font-serif font-bold text-gold-light">Sneha Sarees</h1>
          <p className="text-xs text-ivory/85 mt-1 tracking-wide">
            Retail Billing, Inventory &amp; CRM • Sarees • Kurtis • Lehengas
          </p>
        </div>

        <form onSubmit={handleSubmit} className="p-8 space-y-5">
          <div className="text-center">
            <h2 className="text-xl font-serif font-bold text-maroon">Staff & Owner Sign In</h2>
            <p className="text-xs text-gray-500 mt-0.5">
              Secure role-based counter & management access
            </p>
          </div>

          <ZariDivider />

          {error && (
            <div className="p-3 rounded-xl bg-coral/15 border border-coral text-maroon text-xs font-semibold">
              {error}
            </div>
          )}

          <div>
            <label className="block text-xs font-bold uppercase tracking-wider text-maroon mb-1.5">
              Username
            </label>
            <div className="relative">
              <User className="w-4 h-4 text-maroon/60 absolute left-3.5 top-3.5" />
              <input
                type="text"
                required
                autoFocus
                autoComplete="username"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="Enter username"
                className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-gold/60 bg-ivory-light/50 focus:outline-none focus:ring-2 focus:ring-maroon text-sm"
              />
            </div>
          </div>

          <div>
            <label className="block text-xs font-bold uppercase tracking-wider text-maroon mb-1.5">
              Password
            </label>
            <div className="relative">
              <Lock className="w-4 h-4 text-maroon/60 absolute left-3.5 top-3.5" />
              <input
                type="password"
                required
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter password"
                className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-gold/60 bg-ivory-light/50 focus:outline-none focus:ring-2 focus:ring-maroon text-sm"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full py-3 rounded-xl bg-maroon text-white font-semibold text-sm hover:bg-maroon-dark border border-gold transition flex items-center justify-center gap-2 disabled:opacity-60 shadow-ethnic"
          >
            <Sparkles className="w-4 h-4 text-gold-light" />
            <span>{submitting ? 'Signing In...' : 'Sign In to Counter'}</span>
          </button>
        </form>
      </div>
    </div>
  );
};
