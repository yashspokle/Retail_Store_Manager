import React from 'react';

interface StatCardProps {
  label: string;
  value: string | number;
  sublabel?: string;
  icon: React.ReactNode;
  accent?: 'maroon' | 'gold' | 'teal' | 'coral';
}

export const StatCard: React.FC<StatCardProps> = ({
  label,
  value,
  sublabel,
  icon,
  accent = 'maroon',
}) => {
  const accentMap = {
    maroon: 'border-l-maroon bg-white',
    gold: 'border-l-gold bg-white',
    teal: 'border-l-teal bg-white',
    coral: 'border-l-coral bg-white',
  };
  const iconBg = {
    maroon: 'bg-maroon/10 text-maroon',
    gold: 'bg-gold/20 text-gold-dark',
    teal: 'bg-teal/10 text-teal',
    coral: 'bg-coral/15 text-coral-dark',
  };

  return (
    <div className={`rounded-2xl border border-gold/40 border-l-4 ${accentMap[accent]} p-5 shadow-ethnic`}>
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-maroon/70">{label}</p>
          <p className="text-2xl font-bold text-[#2A181D] mt-1">{value}</p>
          {sublabel && <p className="text-xs text-gray-500 mt-1">{sublabel}</p>}
        </div>
        <div className={`p-3 rounded-xl ${iconBg[accent]}`}>{icon}</div>
      </div>
    </div>
  );
};
