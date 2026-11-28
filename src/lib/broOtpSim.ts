export type FilterMode = 'ALL' | 'OTP_ONLY' | 'KEYWORD';

export type DeliveryStatus = 'SENT' | 'FAILED' | 'FILTERED' | 'PENDING';

export interface SimMessage {
  id: number;
  sender: string;
  simLabel: string;
  body: string;
  extractedOtp: string | null;
  status: DeliveryStatus;
  telegramMessageId: number | null;
  errorMessage: string | null;
  migratedRoute: boolean;
  createdAt: number;
}

export interface SimDevice {
  deviceId: string;
  deviceName: string;
  phoneNumber: string;
  simInfo: string;
  batteryLevel: number;
  lastSeenEpochMs: number;
  isLocal: boolean;
}

export interface AdminRecord {
  userId: string;
  passwordSalt: string;
  passwordHash: string;
  securityQuestion: string;
  answerSalt: string;
  answerHash: string;
}

export function extractOtpCode(body: string): string | null {
  const contextMatch = body.match(
    /(?:otp|code|pin|verification|verify|passcode|2fa|auth|login|confirm|token|secret)[\s:is#-]*([A-Z0-9]{4,8}|[0-9]{4,8})/i
  );
  if (contextMatch?.[1] && /\d/.test(contextMatch[1])) {
    return contextMatch[1];
  }
  const trailingMatch = body.match(
    /\b([0-9]{4,8})\b[\s\S]{0,24}(?:is your|verification|otp|code|pin|passcode|expires)/i
  );
  if (trailingMatch?.[1]) {
    return trailingMatch[1];
  }
  const digits = [...body.matchAll(/\b([0-9]{4,8})\b/g)].map((m) => m[1]);
  if (digits.length === 1) {
    const num = Number(digits[0]);
    if (Number.isNaN(num) || num < 1900 || num > 2100) {
      return digits[0];
    }
  }
  return null;
}

export function evaluateForwardingRule(
  sender: string,
  body: string,
  otp: string | null,
  mode: FilterMode,
  keywords: string[],
  blockedSenders: string[]
): boolean {
  const normalizedSender = sender.trim().toLowerCase();
  const isBlocked = blockedSenders.some((b) => {
    const clean = b.trim().toLowerCase();
    return clean.length > 0 && (normalizedSender === clean || normalizedSender.includes(clean));
  });
  if (isBlocked) return false;

  if (mode === 'ALL') return true;
  if (mode === 'OTP_ONLY') return otp !== null;
  const lower = body.toLowerCase();
  return keywords.some((kw) => kw.trim().length > 0 && lower.includes(kw.toLowerCase()));
}

function bytesToBase64(bytes: Uint8Array): string {
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

export function generateSaltBase64(): string {
  const arr = new Uint8Array(16);
  crypto.getRandomValues(arr);
  return bytesToBase64(arr);
}

export function generateHighSecurityAdminPreset() {
  const idChars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const pwChars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*';
  const ansChars = 'abcdefghjkmnpqrstuvwxyz23456789';
  const pick = (len: number, alphabet: string) => {
    const bytes = new Uint8Array(len);
    crypto.getRandomValues(bytes);
    return Array.from(bytes, (b) => alphabet[b % alphabet.length]).join('');
  };
  return {
    userId: `ADMIN-${pick(8, idChars)}`,
    password: pick(16, pwChars),
    securityQuestion: 'What is your device recovery passphrase?',
    securityAnswer: pick(10, ansChars),
  };
}

export async function pbkdf2Sha256(secret: string, saltBase64: string): Promise<string> {
  const enc = new TextEncoder();
  const keyMaterial = await crypto.subtle.importKey(
    'raw',
    enc.encode(secret),
    'PBKDF2',
    false,
    ['deriveBits']
  );
  const saltRaw = Uint8Array.from(atob(saltBase64), (c) => c.charCodeAt(0));
  const derived = await crypto.subtle.deriveBits(
    {
      name: 'PBKDF2',
      salt: saltRaw,
      iterations: 120000,
      hash: 'SHA-256',
    },
    keyMaterial,
    256
  );
  return bytesToBase64(new Uint8Array(derived));
}
