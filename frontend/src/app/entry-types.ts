// Form options. These mirror the entry_type table; later the backend will send them.
const PAID = ['CASH', 'UPI', 'BANK'];
const ALL = [...PAID, 'CREDIT'];

export const ENTRY_TYPES = [
  { code: 'PURCHASE', label: 'Purchase (maal aaya)', modes: ALL, needsParty: false },
  { code: 'SALE', label: 'Sale (bikri)', modes: ALL, needsParty: false },
  { code: 'PAYMENT_OUT', label: 'Money paid (diye)', modes: PAID, needsParty: true },
  { code: 'PAYMENT_IN', label: 'Money received (mile)', modes: PAID, needsParty: true },
  { code: 'EXPENSE', label: 'Expense (kharcha)', modes: PAID, needsParty: false },
  { code: 'OPENING_RECEIVABLE', label: 'Old balance: they owe me', modes: [], needsParty: true },
  { code: 'OPENING_PAYABLE', label: 'Old balance: I owe them', modes: [], needsParty: true },
];
