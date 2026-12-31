import React from 'react';
import { X } from 'lucide-react';

interface ModalProps {
  open: boolean;
  onClose: () => void;
  title: string;
  subtitle?: string;
  maxWidth?: string;
  children: React.ReactNode;
}

export const Modal: React.FC<ModalProps> = ({
  open,
  onClose,
  title,
  subtitle,
  maxWidth = 'max-w-2xl',
  children,
}) => {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 backdrop-blur-sm p-4 no-print">
      <div className={`w-full ${maxWidth} bg-white rounded-2xl border-2 border-gold/60 shadow-2xl overflow-hidden max-h-[92vh] flex flex-col`}>
        <div className="bg-maroon text-white px-6 py-4 flex items-center justify-between border-b-2 border-gold">
          <div>
            <h3 className="text-xl font-serif font-bold tracking-wide">{title}</h3>
            {subtitle && <p className="text-xs text-ivory/80 mt-0.5">{subtitle}</p>}
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg hover:bg-white/15 text-ivory transition"
          >
            <X className="w-5 h-5" />
          </button>
        </div>
        <div className="p-6 overflow-y-auto flex-1">{children}</div>
      </div>
    </div>
  );
};
