import React, { useState } from 'react';
import {
  AlertTriangle,
  BatteryCharging,
  Bell,
  Check,
  CheckCircle2,
  Copy,
  Inbox,
  Lock,
  MessageSquare,
  Power,
  RefreshCw,
  Search,
  ShieldAlert,
  SlidersHorizontal,
  X,
} from 'lucide-react';
import {
  AdminRecord,
  FilterMode,
  SimDevice,
  SimMessage,
  generateHighSecurityAdminPreset,
  generateSaltBase64,
  pbkdf2Sha256,
} from '../lib/broOtpSim';

export type PhoneTab = 'RELAY' | 'INBOX' | 'RULES';
export type AdminStage = 'LOCKED' | 'SETUP' | 'STEP_1' | 'STEP_2' | 'UNLOCKED';

interface AndroidSimulatorProps {
  relayActive: boolean;
  onToggleRelay: (next: boolean) => void;
  simLabel: string;
  onSaveSimLabel: (next: string) => void;
  smsGranted: boolean;
  onGrantSms: () => void;
  notifGranted: boolean;
  onGrantNotif: () => void;
  deviceRevoked: boolean;
  migratedSupergroupId: string | null;
  gatewayFeedback: string | null;
  onTestGateway: () => void;
  onSendTestOtp: () => void;
  messages: SimMessage[];
  onRetryMessage: (id: number) => void;
  filterMode: FilterMode;
  onChangeFilterMode: (mode: FilterMode) => void;
  keywords: string[];
  onAddKeyword: (kw: string) => void;
  onRemoveKeyword: (kw: string) => void;
  blockedSenders: string[];
  onAddBlockedSender: (sender: string) => void;
  onRemoveBlockedSender: (sender: string) => void;
  devices: SimDevice[];
  nowMs: number;
  onRemoveAndBlockDevice: (deviceId: string) => void;
  adminRecord: AdminRecord | null;
  onSaveAdminRecord: (record: AdminRecord) => void;
  failedAttempts: number;
  lockoutRemainingSec: number;
  onRecordFailedAttempt: () => void;
  onResetFailedAttempts: () => void;
}

export const AndroidSimulator: React.FC<AndroidSimulatorProps> = ({
  relayActive,
  onToggleRelay,
  simLabel,
  onSaveSimLabel,
  smsGranted,
  onGrantSms,
  notifGranted,
  onGrantNotif,
  deviceRevoked,
  migratedSupergroupId,
  gatewayFeedback,
  onTestGateway,
  onSendTestOtp,
  messages,
  onRetryMessage,
  filterMode,
  onChangeFilterMode,
  keywords,
  onAddKeyword,
  onRemoveKeyword,
  blockedSenders,
  onAddBlockedSender,
  onRemoveBlockedSender,
  devices,
  nowMs,
  onRemoveAndBlockDevice,
  adminRecord,
  onSaveAdminRecord,
  lockoutRemainingSec,
  onRecordFailedAttempt,
  onResetFailedAttempts,
}) => {
  const [tab, setTab] = useState<PhoneTab>('RELAY');
  const [simDraft, setSimDraft] = useState(simLabel);
  const [kwInput, setKwInput] = useState('');
  const [blockedInput, setBlockedInput] = useState('');
  const [copiedId, setCopiedId] = useState<number | null>(null);
  const [batteryPromptOpen, setBatteryPromptOpen] = useState(false);

  // Admin auth state
  const [adminStage, setAdminStage] = useState<AdminStage>('LOCKED');
  const [setupUserId, setSetupUserId] = useState('');
  const [setupPassword, setSetupPassword] = useState('');
  const [setupQuestion, setSetupQuestion] = useState('What is your device recovery passphrase?');
  const [setupAnswer, setSetupAnswer] = useState('');
  const [loginUserId, setLoginUserId] = useState('');
  const [loginPassword, setLoginPassword] = useState('');
  const [loginAnswer, setLoginAnswer] = useState('');
  const [authError, setAuthError] = useState<string | null>(null);

  // Admin panel state
  const [deviceFilter, setDeviceFilter] = useState<'ALL' | 'ONLINE' | 'OFFLINE'>('ALL');
  const [deviceSearch, setDeviceSearch] = useState('');
  const [confirmBlockDevice, setConfirmBlockDevice] = useState<SimDevice | null>(null);

  const openAdminFlow = () => {
    setAuthError(null);
    if (!adminRecord) {
      const preset = generateHighSecurityAdminPreset();
      setSetupUserId(preset.userId);
      setSetupPassword(preset.password);
      setSetupQuestion(preset.securityQuestion);
      setSetupAnswer(preset.securityAnswer);
      setAdminStage('SETUP');
    } else {
      setLoginUserId('');
      setLoginPassword('');
      setLoginAnswer('');
      setAdminStage('STEP_1');
    }
  };

  const handleRegenerate = () => {
    const preset = generateHighSecurityAdminPreset();
    setSetupUserId(preset.userId);
    setSetupPassword(preset.password);
    setSetupQuestion(preset.securityQuestion);
    setSetupAnswer(preset.securityAnswer);
    setAuthError(null);
  };

  const handleSaveSetup = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!setupUserId.trim() || setupPassword.length < 8 || !setupQuestion.trim() || !setupAnswer.trim()) {
      setAuthError('User ID, 8+ char password, question, and answer are required.');
      return;
    }
    const pSalt = generateSaltBase64();
    const pHash = await pbkdf2Sha256(setupPassword.trim(), pSalt);
    const aSalt = generateSaltBase64();
    const aHash = await pbkdf2Sha256(setupAnswer.trim().toLowerCase(), aSalt);
    onSaveAdminRecord({
      userId: setupUserId.trim(),
      passwordSalt: pSalt,
      passwordHash: pHash,
      securityQuestion: setupQuestion.trim(),
      answerSalt: aSalt,
      answerHash: aHash,
    });
    setAuthError(null);
    setAdminStage('UNLOCKED');
  };

  const handleStepOne = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!adminRecord || lockoutRemainingSec > 0) return;
    const candidateHash = await pbkdf2Sha256(loginPassword.trim(), adminRecord.passwordSalt);
    if (loginUserId.trim() === adminRecord.userId && candidateHash === adminRecord.passwordHash) {
      onResetFailedAttempts();
      setAuthError(null);
      setAdminStage('STEP_2');
    } else {
      onRecordFailedAttempt();
      setAuthError('Invalid Admin User ID or password.');
    }
  };

  const handleStepTwo = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!adminRecord) return;
    const candidateAnswerHash = await pbkdf2Sha256(
      loginAnswer.trim().toLowerCase(),
      adminRecord.answerSalt
    );
    if (candidateAnswerHash === adminRecord.answerHash) {
      setAuthError(null);
      setAdminStage('UNLOCKED');
    } else {
      setAuthError('Security answer did not match.');
    }
  };

  const handleCopyOtp = (id: number, otp: string) => {
    navigator.clipboard?.writeText(otp);
    setCopiedId(id);
    setTimeout(() => setCopiedId((prev) => (prev === id ? null : prev)), 1500);
  };

  const onlineCount = devices.filter((d) => nowMs - d.lastSeenEpochMs <= 90_000).length;
  const offlineCount = devices.length - onlineCount;
  const visibleDevices = devices.filter((d) => {
    const isOnline = nowMs - d.lastSeenEpochMs <= 90_000;
    const matchesStatus =
      deviceFilter === 'ALL' ||
      (deviceFilter === 'ONLINE' && isOnline) ||
      (deviceFilter === 'OFFLINE' && !isOnline);
    const q = deviceSearch.trim().toLowerCase();
    const matchesQuery =
      !q ||
      d.deviceName.toLowerCase().includes(q) ||
      d.deviceId.toLowerCase().includes(q) ||
      d.phoneNumber.toLowerCase().includes(q);
    return matchesStatus && matchesQuery;
  });

  const formatLastSeen = (epoch: number) => {
    const sec = Math.max(0, Math.floor((nowMs - epoch) / 1000));
    if (sec < 60) return `${sec}s ago`;
    if (sec < 3600) return `${Math.floor(sec / 60)}m ago`;
    return `${Math.floor(sec / 3600)}h ago`;
  };

  return (
    <div className="relative mx-auto w-full max-w-[390px] rounded-[36px] border border-zinc-800 bg-black p-3 shadow-2xl">
      {/* Inner Android viewport */}
      <div className="relative flex h-[740px] flex-col overflow-hidden rounded-[26px] border border-zinc-900 bg-black text-white">
        {/* Android Status Bar */}
        <div className="flex items-center justify-between px-5 pt-3 pb-2 text-[11px] font-mono tabular-nums text-zinc-400">
          <span>09:41</span>
          <div className="h-3.5 w-16 rounded-full bg-zinc-900 border border-zinc-800" />
          <span>5G · 94%</span>
        </div>

        {/* Main Scrollable Content */}
        {adminStage === 'UNLOCKED' ? (
          <div className="flex-1 overflow-y-auto px-4 pb-6 pt-2 space-y-4">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h2 className="text-lg font-semibold tracking-tight text-white">Admin Panel</h2>
                <p className="text-xs text-zinc-400">Connected Device Registry</p>
              </div>
              <button
                type="button"
                onClick={() => {
                  setAdminStage('LOCKED');
                  setTab('RULES');
                }}
                className="inline-flex items-center gap-1.5 rounded-lg border border-zinc-800 bg-zinc-950 px-3 py-1.5 text-xs font-medium text-white hover:bg-zinc-900 whitespace-nowrap"
              >
                <Lock className="h-3.5 w-3.5" />
                Lock &amp; Exit
              </button>
            </div>

            {/* Summary Tiles */}
            <div className="grid grid-cols-3 gap-2">
              <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-3">
                <div className="text-[11px] text-zinc-400">Total</div>
                <div className="mt-0.5 font-mono text-xl font-bold tabular-nums text-white">
                  {devices.length}
                </div>
              </div>
              <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-3">
                <div className="text-[11px] text-zinc-400">Online</div>
                <div className="mt-0.5 font-mono text-xl font-bold tabular-nums text-emerald-400">
                  {onlineCount}
                </div>
              </div>
              <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-3">
                <div className="text-[11px] text-zinc-400">Offline</div>
                <div className="mt-0.5 font-mono text-xl font-bold tabular-nums text-zinc-400">
                  {offlineCount}
                </div>
              </div>
            </div>

            {/* Filter Chips */}
            <div className="flex items-center gap-2">
              {(['ALL', 'ONLINE', 'OFFLINE'] as const).map((f) => {
                const active = deviceFilter === f;
                const count = f === 'ALL' ? devices.length : f === 'ONLINE' ? onlineCount : offlineCount;
                const label = f === 'ALL' ? 'Total' : f === 'ONLINE' ? 'Online' : 'Offline';
                return (
                  <button
                    key={f}
                    type="button"
                    onClick={() => setDeviceFilter(f)}
                    className={`rounded-lg border px-2.5 py-1 text-xs font-medium transition-colors whitespace-nowrap ${
                      active
                        ? 'border-white bg-white text-black'
                        : 'border-zinc-800 bg-zinc-950 text-zinc-300 hover:bg-zinc-900'
                    }`}
                  >
                    {label} ({count})
                  </button>
                );
              })}
            </div>

            {/* Search */}
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-zinc-500" />
              <input
                type="text"
                value={deviceSearch}
                onChange={(e) => setDeviceSearch(e.target.value)}
                placeholder="Search phone number, device, or ID"
                className="w-full rounded-xl border border-zinc-800 bg-zinc-950 py-2 pl-9 pr-3 text-xs text-white placeholder:text-zinc-500 focus:border-white focus:outline-none"
              />
            </div>

            {/* Device List */}
            <div className="space-y-2.5">
              {visibleDevices.length === 0 ? (
                <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-4 text-xs text-zinc-400">
                  No devices match the active search or filter.
                </div>
              ) : (
                visibleDevices.map((dev) => {
                  const isOnline = nowMs - dev.lastSeenEpochMs <= 90_000;
                  return (
                    <div
                      key={dev.deviceId}
                      className="rounded-xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2"
                    >
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <div className="text-sm font-semibold text-white">{dev.deviceName}</div>
                          <div className="font-mono text-[11px] text-zinc-400">
                            {dev.deviceId} · {dev.phoneNumber}
                          </div>
                        </div>
                        <span
                          className={`font-mono text-[11px] font-medium ${
                            isOnline ? 'text-emerald-400' : 'text-zinc-500'
                          }`}
                        >
                          {isOnline ? 'Online' : 'Offline'}
                        </span>
                      </div>
                      <div className="text-[11px] text-zinc-400 font-mono tabular-nums">
                        SIM: {dev.simInfo} · Battery: {dev.batteryLevel}% · {formatLastSeen(dev.lastSeenEpochMs)}
                      </div>
                      <div className="flex justify-end pt-1">
                        <button
                          type="button"
                          onClick={() => setConfirmBlockDevice(dev)}
                          className="rounded-lg border border-red-500/50 px-3 py-1.5 text-xs font-medium text-red-400 hover:bg-red-950/40"
                        >
                          Remove &amp; Block Device
                        </button>
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          </div>
        ) : (
          <>
            <div className="flex-1 overflow-y-auto px-4 pb-4 pt-2 space-y-3.5">
              {tab === 'RELAY' && (
                <>
                  <div>
                    <h2 className="text-xl font-bold tracking-tight text-white">BRO OTP</h2>
                    <p className="text-xs text-zinc-400">Real-time SMS &amp; OTP Telegram Relay</p>
                  </div>

                  {deviceRevoked && (
                    <div className="rounded-2xl border border-red-500/70 bg-zinc-950 p-3.5 flex gap-2.5">
                      <AlertTriangle className="h-4 w-4 text-red-400 shrink-0 mt-0.5" />
                      <div className="space-y-1">
                        <div className="text-xs font-semibold text-white">
                          Device Access Revoked by Admin
                        </div>
                        <p className="text-[11px] leading-relaxed text-zinc-400">
                          This device was removed and blocked. SMS forwarding and message logging are disabled.
                        </p>
                      </div>
                    </div>
                  )}

                  {/* Hero Status Banner */}
                  <div
                    className={`rounded-2xl border p-4 flex items-center justify-between gap-3 ${
                      relayActive && !deviceRevoked
                        ? 'border-emerald-500/60 bg-zinc-950'
                        : 'border-zinc-800 bg-zinc-950'
                    }`}
                  >
                    <div>
                      <div
                        className={`text-base font-bold tracking-tight ${
                          relayActive && !deviceRevoked ? 'text-emerald-400' : 'text-amber-400'
                        }`}
                      >
                        {relayActive && !deviceRevoked ? 'RELAY ACTIVE' : 'STANDBY'}
                      </div>
                      <p className="text-[11px] text-zinc-400 mt-0.5">
                        {relayActive && !deviceRevoked
                          ? `Foreground SMS bridge active on ${simLabel}`
                          : 'Toggle to start persistent SMS-relay service'}
                      </p>
                    </div>
                    <button
                      type="button"
                      disabled={deviceRevoked || !smsGranted}
                      onClick={() => onToggleRelay(!relayActive)}
                      aria-label="Toggle SMS Relay Service"
                      className={`relative h-7 w-12 shrink-0 rounded-full transition-colors ${
                        relayActive && !deviceRevoked
                          ? 'bg-white'
                          : 'bg-zinc-800'
                      } disabled:opacity-40`}
                    >
                      <span
                        className={`block h-5 w-5 rounded-full transition-transform ${
                          relayActive && !deviceRevoked
                            ? 'translate-x-6 bg-black'
                            : 'translate-x-1 bg-white'
                        }`}
                      />
                    </button>
                  </div>

                  {/* SIM Label */}
                  <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2">
                    <div className="text-xs font-semibold text-white">SIM Label</div>
                    <div className="flex gap-2">
                      <input
                        type="text"
                        value={simDraft}
                        onChange={(e) => setSimDraft(e.target.value)}
                        className="flex-1 rounded-xl border border-zinc-800 bg-black px-3 py-1.5 text-xs text-white focus:border-white focus:outline-none"
                      />
                      <button
                        type="button"
                        onClick={() => onSaveSimLabel(simDraft)}
                        className="rounded-xl bg-white px-3.5 py-1.5 text-xs font-semibold text-black hover:bg-zinc-200"
                      >
                        Save
                      </button>
                    </div>
                  </div>

                  {/* Permission Cards */}
                  <div className="space-y-2">
                    <div className="text-xs font-semibold text-zinc-300">Runtime Permissions</div>
                    <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-3 flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2.5">
                        {smsGranted ? (
                          <CheckCircle2 className="h-4 w-4 text-emerald-400 shrink-0" />
                        ) : (
                          <MessageSquare className="h-4 w-4 text-white shrink-0" />
                        )}
                        <div>
                          <div className="text-xs font-medium text-white">SMS Receive &amp; Read</div>
                          <div className="text-[11px] text-zinc-400">
                            {smsGranted ? 'Granted · Intercepting SMS PDUs' : 'Required to capture OTPs'}
                          </div>
                        </div>
                      </div>
                      {!smsGranted && (
                        <button
                          type="button"
                          onClick={onGrantSms}
                          className="rounded-lg bg-white px-2.5 py-1 text-[11px] font-semibold text-black"
                        >
                          Grant
                        </button>
                      )}
                    </div>
                    <div className="rounded-xl border border-zinc-800 bg-zinc-950 p-3 flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2.5">
                        {notifGranted ? (
                          <CheckCircle2 className="h-4 w-4 text-emerald-400 shrink-0" />
                        ) : (
                          <Bell className="h-4 w-4 text-white shrink-0" />
                        )}
                        <div>
                          <div className="text-xs font-medium text-white">Foreground Notification</div>
                          <div className="text-[11px] text-zinc-400">
                            {notifGranted ? 'Granted · Persistent relay alert' : 'Required on Android 13+'}
                          </div>
                        </div>
                      </div>
                      {!notifGranted && (
                        <button
                          type="button"
                          onClick={onGrantNotif}
                          className="rounded-lg bg-white px-2.5 py-1 text-[11px] font-semibold text-black"
                        >
                          Grant
                        </button>
                      )}
                    </div>
                  </div>

                  {/* Built-in Telegram Gateway Card (Read-only, secrets hidden) */}
                  <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2.5">
                    <div className="text-xs font-semibold text-white">Built-in Telegram Gateway</div>
                    <p className="text-[11px] text-emerald-400">
                      Configured via BuildConfig secrets (Bot Token &amp; Chat ID protected)
                    </p>
                    {migratedSupergroupId && (
                      <p className="font-mono text-[11px] text-zinc-400">
                        Supergroup migration cached · {migratedSupergroupId}
                      </p>
                    )}
                    {gatewayFeedback && (
                      <p className="text-[11px] text-white bg-zinc-900 rounded-lg px-2.5 py-1.5 border border-zinc-800">
                        {gatewayFeedback}
                      </p>
                    )}
                    <div className="space-y-2 pt-0.5">
                      <button
                        type="button"
                        onClick={onTestGateway}
                        className="w-full rounded-xl border border-zinc-800 bg-black py-2 text-xs font-medium text-white hover:bg-zinc-900"
                      >
                        Test Built-in Telegram Gateway
                      </button>
                      <button
                        type="button"
                        disabled={deviceRevoked}
                        onClick={onSendTestOtp}
                        className="w-full rounded-xl bg-white py-2 text-xs font-semibold text-black hover:bg-zinc-200 disabled:opacity-40"
                      >
                        Send Test OTP to Telegram
                      </button>
                    </div>
                  </div>
                </>
              )}

              {tab === 'INBOX' && (
                <>
                  <div>
                    <h2 className="text-xl font-bold tracking-tight text-white">Inbox</h2>
                    <p className="text-xs text-zinc-400">
                      {messages.length} intercepted messages recorded locally
                    </p>
                  </div>

                  {messages.length === 0 ? (
                    <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-4 text-xs text-zinc-400">
                      No messages recorded yet. Send a test OTP or simulate an incoming SMS.
                    </div>
                  ) : (
                    <div className="space-y-2.5">
                      {messages.map((msg) => (
                        <div
                          key={msg.id}
                          className="rounded-2xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2.5"
                        >
                          <div className="flex items-start justify-between gap-2">
                            <div>
                              <div className="text-xs font-semibold text-white">{msg.sender}</div>
                              <div className="font-mono text-[11px] text-zinc-400 tabular-nums">
                                {msg.simLabel} · {new Date(msg.createdAt).toLocaleTimeString()}
                              </div>
                            </div>
                            <span
                              className={`rounded-full bg-zinc-900 px-2.5 py-0.5 font-mono text-[11px] font-medium ${
                                msg.status === 'SENT'
                                  ? 'text-emerald-400'
                                  : msg.status === 'FAILED'
                                    ? 'text-red-400'
                                    : 'text-zinc-400'
                              }`}
                            >
                              {msg.status === 'SENT'
                                ? 'Telegram ✓'
                                : msg.status === 'FAILED'
                                  ? 'Failed'
                                  : 'Filtered'}
                            </span>
                          </div>

                          {msg.extractedOtp && (
                            <div className="flex items-center justify-between rounded-xl bg-zinc-900 px-3 py-2">
                              <div>
                                <div className="text-[10px] text-zinc-400">Extracted OTP</div>
                                <div className="font-mono text-base font-bold tabular-nums text-white">
                                  {msg.extractedOtp}
                                </div>
                              </div>
                              <button
                                type="button"
                                onClick={() => handleCopyOtp(msg.id, msg.extractedOtp!)}
                                className="rounded-lg p-1.5 text-zinc-300 hover:bg-zinc-800 hover:text-white"
                                aria-label="Copy OTP"
                              >
                                {copiedId === msg.id ? (
                                  <Check className="h-4 w-4 text-emerald-400" />
                                ) : (
                                  <Copy className="h-4 w-4" />
                                )}
                              </button>
                            </div>
                          )}

                          <p className="text-xs leading-relaxed text-zinc-200">{msg.body}</p>

                          {msg.migratedRoute && (
                            <div className="font-mono text-[10px] text-emerald-400">
                              Auto-migrated to supergroup (-100…) and retried
                            </div>
                          )}

                          {msg.errorMessage && (
                            <div className="text-[11px] text-red-400">{msg.errorMessage}</div>
                          )}

                          <div className="flex justify-end">
                            <button
                              type="button"
                              onClick={() => onRetryMessage(msg.id)}
                              className="inline-flex items-center gap-1.5 rounded-lg border border-zinc-800 px-2.5 py-1 text-[11px] font-medium text-white hover:bg-zinc-900"
                            >
                              <RefreshCw className="h-3 w-3" />
                              Retry / Re-forward
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </>
              )}

              {tab === 'RULES' && (
                <>
                  <div>
                    <h2 className="text-xl font-bold tracking-tight text-white">Rules</h2>
                    <p className="text-xs text-zinc-400">
                      Filter criteria, background reliability, and admin access
                    </p>
                  </div>

                  {/* Filter Mode */}
                  <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2">
                    <div className="text-xs font-semibold text-white">Forwarding Filter Mode</div>
                    {(
                      [
                        ['ALL', 'Forward all SMS', 'Relay every incoming message'],
                        ['OTP_ONLY', 'OTP-only messages', 'Require extracted verification code'],
                        ['KEYWORD', 'Keyword-matched messages', 'Match active keyword list'],
                      ] as const
                    ).map(([mode, title, desc]) => (
                      <button
                        key={mode}
                        type="button"
                        onClick={() => onChangeFilterMode(mode)}
                        className="w-full flex items-start gap-2.5 rounded-xl px-2 py-1.5 text-left hover:bg-zinc-900"
                      >
                        <span
                          className={`mt-0.5 h-4 w-4 rounded-full border flex items-center justify-center shrink-0 ${
                            filterMode === mode ? 'border-white' : 'border-zinc-600'
                          }`}
                        >
                          {filterMode === mode && <span className="h-2 w-2 rounded-full bg-white" />}
                        </span>
                        <div>
                          <div className="text-xs font-medium text-white">{title}</div>
                          <div className="text-[11px] text-zinc-400">{desc}</div>
                        </div>
                      </button>
                    ))}
                  </div>

                  {/* Keyword Chips */}
                  <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2.5">
                    <div className="text-xs font-semibold text-white">Keyword Filters</div>
                    <div className="flex gap-2">
                      <input
                        type="text"
                        value={kwInput}
                        onChange={(e) => setKwInput(e.target.value)}
                        placeholder="Add keyword"
                        className="flex-1 rounded-xl border border-zinc-800 bg-black px-3 py-1.5 text-xs text-white placeholder:text-zinc-500 focus:border-white focus:outline-none"
                      />
                      <button
                        type="button"
                        onClick={() => {
                          if (kwInput.trim()) {
                            onAddKeyword(kwInput.trim());
                            setKwInput('');
                          }
                        }}
                        className="rounded-xl bg-white px-3 py-1.5 text-xs font-semibold text-black"
                      >
                        Add
                      </button>
                    </div>
                    <div className="flex flex-wrap gap-1.5">
                      {keywords.map((kw) => (
                        <button
                          key={kw}
                          type="button"
                          onClick={() => onRemoveKeyword(kw)}
                          className="inline-flex items-center gap-1 rounded-lg border border-zinc-800 bg-zinc-900 px-2.5 py-1 text-[11px] text-white hover:border-zinc-600"
                        >
                          <span>{kw}</span>
                          <X className="h-3 w-3 text-zinc-400" />
                        </button>
                      ))}
                    </div>
                  </div>

                  {/* Blocked Senders */}
                  <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2.5">
                    <div className="text-xs font-semibold text-white">Blocked Senders</div>
                    <div className="flex gap-2">
                      <input
                        type="text"
                        value={blockedInput}
                        onChange={(e) => setBlockedInput(e.target.value)}
                        placeholder="Sender ID or number"
                        className="flex-1 rounded-xl border border-zinc-800 bg-black px-3 py-1.5 text-xs text-white placeholder:text-zinc-500 focus:border-white focus:outline-none"
                      />
                      <button
                        type="button"
                        onClick={() => {
                          if (blockedInput.trim()) {
                            onAddBlockedSender(blockedInput.trim());
                            setBlockedInput('');
                          }
                        }}
                        className="rounded-xl bg-white px-3 py-1.5 text-xs font-semibold text-black"
                      >
                        Block
                      </button>
                    </div>
                    {blockedSenders.length === 0 ? (
                      <div className="text-[11px] text-zinc-500">No senders blocked.</div>
                    ) : (
                      <div className="flex flex-wrap gap-1.5">
                        {blockedSenders.map((s) => (
                          <button
                            key={s}
                            type="button"
                            onClick={() => onRemoveBlockedSender(s)}
                            className="inline-flex items-center gap-1 rounded-lg border border-zinc-800 bg-zinc-900 px-2.5 py-1 text-[11px] text-white hover:border-zinc-600"
                          >
                            <span>{s}</span>
                            <X className="h-3 w-3 text-zinc-400" />
                          </button>
                        ))}
                      </div>
                    )}
                  </div>

                  {/* Battery Optimization */}
                  <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2">
                    <div className="flex items-center gap-2 text-xs font-semibold text-white">
                      <BatteryCharging className="h-4 w-4" />
                      <span>Battery Optimization</span>
                    </div>
                    <p className="text-[11px] text-zinc-400">
                      Exempt BRO OTP from Doze restrictions for uninterrupted background delivery.
                    </p>
                    <button
                      type="button"
                      onClick={() => setBatteryPromptOpen(true)}
                      className="w-full rounded-xl border border-zinc-800 bg-black py-2 text-xs font-medium text-white hover:bg-zinc-900"
                    >
                      Open Battery Optimization Settings
                    </button>
                  </div>

                  {/* Admin Login Card */}
                  <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-3.5 space-y-2">
                    <div className="flex items-center gap-2 text-xs font-semibold text-white">
                      <ShieldAlert className="h-4 w-4" />
                      <span>Admin Login &amp; Device Control</span>
                    </div>
                    <p className="text-[11px] text-zinc-400">
                      Two-step verified console for connected device heartbeats and access revocation.
                    </p>
                    <button
                      type="button"
                      onClick={openAdminFlow}
                      className="w-full rounded-xl bg-white py-2 text-xs font-semibold text-black hover:bg-zinc-200"
                    >
                      Unlock Admin Panel
                    </button>
                  </div>
                </>
              )}
            </div>

            {/* Material 3 Bottom Navigation Bar */}
            <div className="grid grid-cols-3 border-t border-zinc-900 bg-zinc-950 px-2 py-2">
              {(
                [
                  ['RELAY', 'Relay', Power],
                  ['INBOX', 'Inbox', Inbox],
                  ['RULES', 'Rules', SlidersHorizontal],
                ] as const
              ).map(([key, label, IconComp]) => {
                const active = tab === key;
                return (
                  <button
                    key={key}
                    type="button"
                    onClick={() => setTab(key)}
                    className="flex flex-col items-center justify-center gap-1 py-1"
                  >
                    <span
                      className={`rounded-full px-4 py-1 transition-colors ${
                        active ? 'bg-zinc-800 text-white' : 'text-zinc-500'
                      }`}
                    >
                      <IconComp className="h-4 w-4" />
                    </span>
                    <span className={`text-[11px] font-medium ${active ? 'text-white' : 'text-zinc-500'}`}>
                      {label}
                    </span>
                  </button>
                );
              })}
            </div>
          </>
        )}

        {/* Admin Auth Modal Overlay */}
        {adminStage !== 'LOCKED' && adminStage !== 'UNLOCKED' && (
          <div className="absolute inset-0 z-20 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm">
            <div className="w-full rounded-2xl border border-zinc-800 bg-zinc-950 p-4 space-y-3">
              {adminStage === 'SETUP' && (
                <form onSubmit={handleSaveSetup} className="space-y-2.5">
                  <div className="text-sm font-semibold text-white">First-Run Admin Setup</div>
                  <p className="text-[11px] text-zinc-400">
                    Generated via SecureRandom and hashed with PBKDF2-HMAC-SHA256 (120k rounds).
                  </p>
                  <input
                    type="text"
                    value={setupUserId}
                    onChange={(e) => setSetupUserId(e.target.value)}
                    placeholder="Admin User ID"
                    className="w-full rounded-xl border border-zinc-800 bg-black px-3 py-1.5 font-mono text-xs text-white"
                  />
                  <input
                    type="text"
                    value={setupPassword}
                    onChange={(e) => setSetupPassword(e.target.value)}
                    placeholder="Password (min 8 chars)"
                    className="w-full rounded-xl border border-zinc-800 bg-black px-3 py-1.5 font-mono text-xs text-white"
                  />
                  <input
                    type="text"
                    value={setupQuestion}
                    onChange={(e) => setSetupQuestion(e.target.value)}
                    placeholder="Security Question"
                    className="w-full rounded-xl border border-zinc-800 bg-black px-3 py-1.5 text-xs text-white"
                  />
                  <input
                    type="text"
                    value={setupAnswer}
                    onChange={(e) => setSetupAnswer(e.target.value)}
                    placeholder="Security Answer"
                    className="w-full rounded-xl border border-zinc-800 bg-black px-3 py-1.5 font-mono text-xs text-white"
                  />
                  {authError && <div className="text-[11px] text-red-400">{authError}</div>}
                  <button
                    type="button"
                    onClick={handleRegenerate}
                    className="w-full rounded-xl border border-zinc-800 py-1.5 text-[11px] font-medium text-white hover:bg-zinc-900"
                  >
                    Generate High-Security Credentials
                  </button>
                  <div className="flex justify-end gap-2 pt-1">
                    <button
                      type="button"
                      onClick={() => setAdminStage('LOCKED')}
                      className="px-3 py-1.5 text-xs text-zinc-400 hover:text-white"
                    >
                      Cancel
                    </button>
                    <button
                      type="submit"
                      className="rounded-xl bg-white px-3.5 py-1.5 text-xs font-semibold text-black"
                    >
                      Save &amp; Unlock
                    </button>
                  </div>
                </form>
              )}

              {adminStage === 'STEP_1' && (
                <form onSubmit={handleStepOne} className="space-y-3">
                  <div className="text-sm font-semibold text-white">Admin Login · Step 1 of 2</div>
                  <input
                    type="text"
                    disabled={lockoutRemainingSec > 0}
                    value={loginUserId}
                    onChange={(e) => setLoginUserId(e.target.value)}
                    placeholder="Admin User ID"
                    className="w-full rounded-xl border border-zinc-800 bg-black px-3 py-2 font-mono text-xs text-white disabled:opacity-40"
                  />
                  <input
                    type="password"
                    disabled={lockoutRemainingSec > 0}
                    value={loginPassword}
                    onChange={(e) => setLoginPassword(e.target.value)}
                    placeholder="Password"
                    className="w-full rounded-xl border border-zinc-800 bg-black px-3 py-2 font-mono text-xs text-white disabled:opacity-40"
                  />
                  {lockoutRemainingSec > 0 ? (
                    <div className="font-mono text-[11px] text-red-400">
                      Lockout active · Retry in {lockoutRemainingSec}s
                    </div>
                  ) : (
                    authError && <div className="text-[11px] text-red-400">{authError}</div>
                  )}
                  <div className="flex justify-end gap-2">
                    <button
                      type="button"
                      onClick={() => setAdminStage('LOCKED')}
                      className="px-3 py-1.5 text-xs text-zinc-400 hover:text-white"
                    >
                      Cancel
                    </button>
                    <button
                      type="submit"
                      disabled={lockoutRemainingSec > 0}
                      className="rounded-xl bg-white px-3.5 py-1.5 text-xs font-semibold text-black disabled:opacity-40"
                    >
                      Continue
                    </button>
                  </div>
                </form>
              )}

              {adminStage === 'STEP_2' && (
                <form onSubmit={handleStepTwo} className="space-y-3">
                  <div className="text-sm font-semibold text-white">Admin Login · Step 2 of 2</div>
                  <p className="text-xs text-zinc-200">{adminRecord?.securityQuestion}</p>
                  <input
                    type="text"
                    value={loginAnswer}
                    onChange={(e) => setLoginAnswer(e.target.value)}
                    placeholder="Security Answer"
                    className="w-full rounded-xl border border-zinc-800 bg-black px-3 py-2 font-mono text-xs text-white"
                  />
                  {authError && <div className="text-[11px] text-red-400">{authError}</div>}
                  <div className="flex justify-end gap-2">
                    <button
                      type="button"
                      onClick={() => setAdminStage('LOCKED')}
                      className="px-3 py-1.5 text-xs text-zinc-400 hover:text-white"
                    >
                      Cancel
                    </button>
                    <button
                      type="submit"
                      className="rounded-xl bg-white px-3.5 py-1.5 text-xs font-semibold text-black"
                    >
                      Verify &amp; Enter
                    </button>
                  </div>
                </form>
              )}
            </div>
          </div>
        )}

        {/* Confirm Block Device Dialog */}
        {confirmBlockDevice && (
          <div className="absolute inset-0 z-30 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm">
            <div className="w-full rounded-2xl border border-zinc-800 bg-zinc-950 p-4 space-y-3">
              <div className="text-sm font-semibold text-white">Remove &amp; Block Device?</div>
              <p className="text-xs text-zinc-400 leading-relaxed">
                Revoking {confirmBlockDevice.deviceName} ({confirmBlockDevice.deviceId}) stops SMS
                forwarding and prevents new messages in the panel.
              </p>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setConfirmBlockDevice(null)}
                  className="px-3 py-1.5 text-xs text-zinc-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={() => {
                    onRemoveAndBlockDevice(confirmBlockDevice.deviceId);
                    setConfirmBlockDevice(null);
                  }}
                  className="rounded-xl bg-red-600 px-3.5 py-1.5 text-xs font-semibold text-white"
                >
                  Remove &amp; Block
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Battery Optimization System Dialog Simulation */}
        {batteryPromptOpen && (
          <div className="absolute inset-0 z-30 flex items-center justify-center bg-black/80 p-4 backdrop-blur-sm">
            <div className="w-full rounded-2xl border border-zinc-800 bg-zinc-950 p-4 space-y-3">
              <div className="text-sm font-semibold text-white">Ignore battery optimizations?</div>
              <p className="text-xs text-zinc-400">
                Allow BRO OTP to run in the background without Android Doze throttling.
              </p>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setBatteryPromptOpen(false)}
                  className="px-3 py-1.5 text-xs text-zinc-400"
                >
                  Deny
                </button>
                <button
                  type="button"
                  onClick={() => setBatteryPromptOpen(false)}
                  className="rounded-xl bg-white px-3.5 py-1.5 text-xs font-semibold text-black"
                >
                  Allow
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
