import React from 'react';

export const PaisleyEmblem: React.FC<{ className?: string }> = ({ className = 'w-8 h-8' }) => (
  <svg viewBox="0 0 64 64" fill="none" className={className} aria-hidden="true">
    <path
      d="M32 8C44 8 52 17 52 28C52 41 39 50 32 58C25 50 12 41 12 28C12 17 20 8 32 8Z"
      stroke="#D6A642"
      strokeWidth="2.5"
      fill="#781F3B"
    />
    <path
      d="M32 16C39 16 44 21 44 28C44 35 37 41 32 46C27 41 20 35 20 28C20 21 25 16 32 16Z"
      stroke="#F8EBD9"
      strokeWidth="1.5"
    />
    <circle cx="32" cy="27" r="4.5" fill="#D6A642" />
  </svg>
);

export const ZariDivider: React.FC<{ className?: string }> = ({ className = '' }) => (
  <div className={`zari-divider w-full my-3 ${className}`} />
);
