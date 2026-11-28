import React, { useEffect, useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, Send, ShieldCheck, Smartphone } from 'lucide-react';
import { AndroidSimulator } from './components/AndroidSimulator';
import {
  AdminRecord,
  FilterMode,
  SimDevice,
  SimMessage,
  evaluateForwardingRule,
  extractOtpCode,
} from './lib/broOtpSim';
import { buildZipBlob } from './lib/zipExport';

type WorkspaceSection = 'SIMULATOR' | 'ARCHITECTURE' | 'SOURCE' | 'WORKFLOW';

const rawAppSources = import.meta.glob(
  [
    '/app/**/*',
    '/build.gradle.kts',
    '/settings.gradle.kts',
    '/gradle.properties',
    '/secrets.defaults.properties',
    '/gradle/libs.versions.toml',
    '/.github/workflows/build-apk.yml',
    '/.env.example',
  ],
  { query: '?raw', import: 'default', eager: true }
) as Record<string, string>;

export default function App() {
  const [section, setSection] = useState<WorkspaceSection>('SIMULATOR');

  // Simulator state mirroring Android Room + DataStore
  const [relayActive, setRelayActive] = useState(true);
  const [simLabel, setSimLabel] = useState('SIM 1 · Primary');
  const [smsGranted, setSmsGranted] = useState(true);
  const [notifGranted, setNotifGranted] = useState(true);
  const [deviceRevoked, setDeviceRevoked] = useState(false);
  const [migratedSupergroupId, setMigratedSupergroupId] = useState<string | null>(null);
  const [simulateSupergroupUpgrade, setSimulateSupergroupUpgrade] = useState(false);
  const [gatewayFeedback, setGatewayFeedback] = useState<string | null>(null);

  const [filterMode, setFilterMode] = useState<FilterMode>('ALL');
  const [keywords, setKeywords] = useState<string[]>(['otp', 'code', 'verification', 'pin', '2fa']);
  const [blockedSenders, setBlockedSenders] = useState<string[]>(['PROMO-SMS']);

  const [nowMs, setNowMs] = useState(() => Date.now());
  const [devices, setDevices] = useState<SimDevice[]>(() => {
    const t = Date.now();
    return [
      {
        deviceId: 'BRO-7F2A91C0',
        deviceName: 'Google Pixel 9 Pro',
        phoneNumber: '+1 415 555 0142',
        simInfo: 'T-Mobile (SIM 1)',
        batteryLevel: 94,
        lastSeenEpochMs: t - 12_000,
        isLocal: true,
      },
      {
        deviceId: 'BRO-3C8E40B2',
        deviceName: 'Samsung Galaxy S24',
        phoneNumber: '+1 415 555 0198',
        simInfo: 'AT&T (SIM 1)',
        batteryLevel: 68,
        lastSeenEpochMs: t - 48_000,
        isLocal: false,
      },
      {
        deviceId: 'BRO-91D4A5E7',
        deviceName: 'Nothing Phone (2)',
        phoneNumber: '+44 7700 900123',
        simInfo: 'Vodafone UK (SIM 2)',
        batteryLevel: 31,
        lastSeenEpochMs: t - 260_000,
        isLocal: false,
      },
    ];
  });

  const [messages, setMessages] = useState<SimMessage[]>(() => {
    const t = Date.now();
    return [
      {
        id: 1,
        sender: 'HDFC-BANK',
        simLabel: 'SIM 1 · Primary',
        body: 'Your OTP for netbanking login is 649201. Do not share this code with anyone.',
        extractedOtp: '649201',
        status: 'SENT',
        telegramMessageId: 4018,
        errorMessage: null,
        migratedRoute: false,
        createdAt: t - 140_000,
      },
      {
        id: 2,
        sender: 'AUTH-CLOUD',
        simLabel: 'SIM 1 · Primary',
        body: 'Verification code: 883104. Valid for 5 minutes.',
        extractedOtp: '883104',
        status: 'SENT',
        telegramMessageId: 4019,
        errorMessage: null,
        migratedRoute: false,
        createdAt: t - 42_000,
      },
    ];
  });

  const [adminRecord, setAdminRecord] = useState<AdminRecord | null>(null);
  const [failedAttempts, setFailedAttempts] = useState(0);
  const [lockoutUntilMs, setLockoutUntilMs] = useState(0);

  // SMS Injection Console
  const [testSender, setTestSender] = useState('STRIPE-AUTH');
  const [testBody, setTestBody] = useState('Your Stripe verification code is 719402. Expires in 10 minutes.');

  // Source Explorer state
  const sourcePaths = useMemo(() => Object.keys(rawAppSources).sort(), []);
  const [selectedFile, setSelectedFile] = useState<string>(
    () =>
      sourcePaths.find((p) => p.endsWith('TelegramGatewayClient.kt')) ||
      sourcePaths[0] ||
      ''
  );
  const [copiedSource, setCopiedSource] = useState(false);

  useEffect(() => {
    const timer = setInterval(() => {
      const t = Date.now();
      setNowMs(t);
      if (relayActive && !deviceRevoked) {
        setDevices((prev) =>
          prev.map((d) => (d.isLocal ? { ...d, lastSeenEpochMs: t, simInfo: simLabel } : d))
        );
      }
    }, 1000);
    return () => clearInterval(timer);
  }, [relayActive, deviceRevoked, simLabel]);

  const lockoutRemainingSec =
    lockoutUntilMs > nowMs ? Math.ceil((lockoutUntilMs - nowMs) / 1000) : 0;

  const dispatchSimulatedSms = (sender: string, body: string) => {
    if (deviceRevoked || !relayActive || !smsGranted) return;
    const otp = extractOtpCode(body);
    const allowed = evaluateForwardingRule(sender, body, otp, filterMode, keywords, blockedSenders);
    const id = Date.now();

    if (!allowed) {
      setMessages((prev) => [
        {
          id,
          sender,
          simLabel,
          body,
          extractedOtp: otp,
          status: 'FILTERED',
          telegramMessageId: null,
          errorMessage: `Excluded by ${filterMode} rule or blocked sender`,
          migratedRoute: false,
          createdAt: id,
        },
        ...prev,
      ]);
      return;
    }

    let migrated = false;
    if (simulateSupergroupUpgrade && !migratedSupergroupId) {
      setMigratedSupergroupId('-1001948273610');
      migrated = true;
    }

    setMessages((prev) => [
      {
        id,
        sender,
        simLabel,
        body,
        extractedOtp: otp,
        status: 'SENT',
        telegramMessageId: Math.floor(4020 + Math.random() * 900),
        errorMessage: null,
        migratedRoute: migrated,
        createdAt: id,
      },
      ...prev,
    ]);
  };

  const handleTestGateway = () => {
    if (simulateSupergroupUpgrade && !migratedSupergroupId) {
      setMigratedSupergroupId('-1001948273610');
      setGatewayFeedback('Supergroup migration detected and cached automatically.');
    } else {
      setGatewayFeedback('Gateway reachable (supergroup verified via BuildConfig).');
    }
  };

  const handleSendTestOtp = () => {
    const code = Math.floor(100000 + Math.random() * 900000).toString();
    dispatchSimulatedSms(
      'BRO-OTP-TEST',
      `Your BRO OTP gateway verification code is ${code}. Valid for 5 minutes.`
    );
    setGatewayFeedback(`Dispatched test OTP ${code} to Telegram Inbox.`);
  };

  const handleExportZip = () => {
    const entries = sourcePaths.map((path) => ({
      path,
      content: rawAppSources[path],
    }));
    const blob = buildZipBlob(entries);
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'bro-otp-android-project.zip';
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleCopyFile = () => {
    if (!selectedFile) return;
    navigator.clipboard?.writeText(rawAppSources[selectedFile] || '');
    setCopiedSource(true);
    setTimeout(() => setCopiedSource(false), 1500);
  };

  return (
    <div className="min-h-screen bg-black text-white flex flex-col">
      {/* 3-Zone Top Bar Contract */}
      <header className="border-b border-zinc-900 bg-black/90 backdrop-blur-md sticky top-0 z-40">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-8 px-6 py-4">
          <a
            href="#top"
            onClick={(e) => {
              e.preventDefault();
              setSection('SIMULATOR');
            }}
            className="font-display text-lg font-bold tracking-tight text-white whitespace-nowrap shrink-0"
          >
            BRO OTP
          </a>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium text-zinc-400">
            {(
              [
                ['SIMULATOR', 'Simulator'],
                ['ARCHITECTURE', 'Architecture'],
                ['SOURCE', 'Source Files'],
                ['WORKFLOW', 'CI Workflow'],
              ] as const
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setSection(key)}
                className={`whitespace-nowrap shrink-0 transition-colors pb-0.5 border-b ${
                  section === key
                    ? 'border-white text-white'
                    : 'border-transparent hover:text-white'
                }`}
              >
                {label}
              </button>
            ))}
          </nav>

          <button
            type="button"
            onClick={handleExportZip}
            className="inline-flex items-center gap-2 rounded-lg bg-white px-4 py-2 text-xs font-semibold text-black hover:bg-zinc-200 transition-colors whitespace-nowrap shrink-0"
          >
            <Download className="h-3.5 w-3.5" />
            Export Android ZIP
          </button>
        </div>
      </header>

      {/* Mobile section switcher */}
      <div className="flex md:hidden border-b border-zinc-900 px-4 py-2 gap-3 overflow-x-auto">
        {(
          [
            ['SIMULATOR', 'Simulator'],
            ['ARCHITECTURE', 'Architecture'],
            ['SOURCE', 'Source Files'],
            ['WORKFLOW', 'CI Workflow'],
          ] as const
        ).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setSection(key)}
            className={`text-xs font-medium whitespace-nowrap shrink-0 px-2.5 py-1 rounded-md ${
              section === key ? 'bg-zinc-800 text-white' : 'text-zinc-400'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      <main className="mx-auto w-full max-w-7xl flex-1 px-6 py-8">
        {section === 'SIMULATOR' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-10 items-start">
            {/* Left Column: Interactive Material 3 Phone */}
            <div className="lg:col-span-5">
              <AndroidSimulator
                relayActive={relayActive}
                onToggleRelay={setRelayActive}
                simLabel={simLabel}
                onSaveSimLabel={setSimLabel}
                smsGranted={smsGranted}
                onGrantSms={() => setSmsGranted(true)}
                notifGranted={notifGranted}
                onGrantNotif={() => setNotifGranted(true)}
                deviceRevoked={deviceRevoked}
                migratedSupergroupId={migratedSupergroupId}
                gatewayFeedback={gatewayFeedback}
                onTestGateway={handleTestGateway}
                onSendTestOtp={handleSendTestOtp}
                messages={messages}
                onRetryMessage={(id) => {
                  const target = messages.find((m) => m.id === id);
                  if (!target || deviceRevoked) return;
                  setMessages((prev) =>
                    prev.map((m) =>
                      m.id === id
                        ? {
                            ...m,
                            status: 'SENT',
                            errorMessage: null,
                            telegramMessageId: Math.floor(4500 + Math.random() * 400),
                          }
                        : m
                    )
                  );
                }}
                filterMode={filterMode}
                onChangeFilterMode={setFilterMode}
                keywords={keywords}
                onAddKeyword={(kw) =>
                  setKeywords((prev) =>
                    prev.includes(kw.toLowerCase()) ? prev : [...prev, kw.toLowerCase()]
                  )
                }
                onRemoveKeyword={(kw) => setKeywords((prev) => prev.filter((k) => k !== kw))}
                blockedSenders={blockedSenders}
                onAddBlockedSender={(s) =>
                  setBlockedSenders((prev) => (prev.includes(s) ? prev : [...prev, s]))
                }
                onRemoveBlockedSender={(s) =>
                  setBlockedSenders((prev) => prev.filter((item) => item !== s))
                }
                devices={devices}
                nowMs={nowMs}
                onRemoveAndBlockDevice={(deviceId) => {
                  const target = devices.find((d) => d.deviceId === deviceId);
                  setDevices((prev) => prev.filter((d) => d.deviceId !== deviceId));
                  if (target?.isLocal) {
                    setDeviceRevoked(true);
                    setRelayActive(false);
                  }
                }}
                adminRecord={adminRecord}
                onSaveAdminRecord={(rec) => setAdminRecord(rec)}
                failedAttempts={failedAttempts}
                lockoutRemainingSec={lockoutRemainingSec}
                onRecordFailedAttempt={() => {
                  const next = failedAttempts + 1;
                  if (next >= 5) {
                    setFailedAttempts(0);
                    setLockoutUntilMs(Date.now() + 30_000);
                  } else {
                    setFailedAttempts(next);
                  }
                }}
                onResetFailedAttempts={() => {
                  setFailedAttempts(0);
                  setLockoutUntilMs(0);
                }}
              />
            </div>

            {/* Right Column: Live SMS Injection & Project Overview */}
            <div className="lg:col-span-7 space-y-8">
              <div className="space-y-3 border-b border-zinc-900 pb-6">
                <div className="flex flex-wrap items-center gap-2 text-xs text-zinc-400">
                  <span>Kotlin 2.1</span>
                  <span aria-hidden="true">·</span>
                  <span>Jetpack Compose Material 3</span>
                  <span aria-hidden="true">·</span>
                  <span>Room + DataStore</span>
                  <span aria-hidden="true">·</span>
                  <span>OkHttp Bot API</span>
                </div>
                <h1 className="font-display text-3xl sm:text-4xl font-bold tracking-tight text-white text-balance">
                  Real-time Android SMS &amp; OTP forwarding bridge to Telegram.
                </h1>
                <p className="text-sm sm:text-base leading-relaxed text-zinc-400 max-w-2xl">
                  Interact with the live Material 3 phone preview on the left, simulate incoming SMS
                  messages and Telegram supergroup migrations below, or inspect and export the
                  complete Gradle project.
                </p>
              </div>

              {/* SMS & Supergroup Migration Harness */}
              <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-6 space-y-5">
                <div className="flex items-center justify-between gap-4">
                  <div>
                    <h2 className="text-base font-semibold text-white">
                      Incoming SMS &amp; Supergroup Migration Harness
                    </h2>
                    <p className="text-xs text-zinc-400 mt-0.5">
                      Dispatches into the simulator&apos;s OtpExtractor, active Rules filter, and Inbox log.
                    </p>
                  </div>
                  <Smartphone className="h-5 w-5 text-zinc-500 shrink-0" />
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <div className="space-y-1.5">
                    <label className="text-xs font-medium text-zinc-300">Sender ID / Number</label>
                    <input
                      type="text"
                      value={testSender}
                      onChange={(e) => setTestSender(e.target.value)}
                      className="w-full rounded-xl border border-zinc-800 bg-black px-3.5 py-2 font-mono text-xs text-white focus:border-white focus:outline-none"
                    />
                  </div>
                  <div className="flex items-end">
                    <label className="flex items-center gap-2.5 cursor-pointer rounded-xl border border-zinc-800 bg-black px-3.5 py-2 w-full">
                      <input
                        type="checkbox"
                        checked={simulateSupergroupUpgrade}
                        onChange={(e) => setSimulateSupergroupUpgrade(e.target.checked)}
                        className="accent-white"
                      />
                      <span className="text-xs text-zinc-200">
                        Simulate Telegram supergroup migration (-100…)
                      </span>
                    </label>
                  </div>
                </div>

                <div className="space-y-1.5">
                  <label className="text-xs font-medium text-zinc-300">SMS Message Body</label>
                  <textarea
                    rows={3}
                    value={testBody}
                    onChange={(e) => setTestBody(e.target.value)}
                    className="w-full rounded-xl border border-zinc-800 bg-black px-3.5 py-2 text-xs text-white focus:border-white focus:outline-none"
                  />
                </div>

                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setTestSender('GOOGLE-2FA');
                        setTestBody('G-592041 is your Google verification code.');
                      }}
                      className="rounded-lg border border-zinc-800 px-3 py-1.5 text-xs text-zinc-300 hover:bg-zinc-900"
                    >
                      Google OTP sample
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setTestSender('PROMO-SMS');
                        setTestBody('Weekend flash sale: 40% off electronics today only.');
                      }}
                      className="rounded-lg border border-zinc-800 px-3 py-1.5 text-xs text-zinc-300 hover:bg-zinc-900"
                    >
                      Blocked sender sample
                    </button>
                  </div>

                  <button
                    type="button"
                    disabled={deviceRevoked || !relayActive}
                    onClick={() => dispatchSimulatedSms(testSender, testBody)}
                    className="inline-flex items-center gap-2 rounded-xl bg-white px-4 py-2 text-xs font-semibold text-black hover:bg-zinc-200 disabled:opacity-40"
                  >
                    <Send className="h-3.5 w-3.5" />
                    Simulate Incoming SMS
                  </button>
                </div>

                {deviceRevoked && (
                  <div className="flex items-center justify-between rounded-xl border border-zinc-800 bg-black px-4 py-3 text-xs">
                    <span className="text-zinc-400">
                      Local simulator device was revoked via Admin Panel.
                    </span>
                    <button
                      type="button"
                      onClick={() => {
                        setDeviceRevoked(false);
                        setRelayActive(true);
                        setDevices((prev) => [
                          {
                            deviceId: 'BRO-7F2A91C0',
                            deviceName: 'Google Pixel 9 Pro',
                            phoneNumber: '+1 415 555 0142',
                            simInfo: simLabel,
                            batteryLevel: 94,
                            lastSeenEpochMs: Date.now(),
                            isLocal: true,
                          },
                          ...prev,
                        ]);
                      }}
                      className="font-semibold text-white underline underline-offset-4"
                    >
                      Re-enroll Local Device
                    </button>
                  </div>
                )}
              </div>

              {/* Key Implementation Modules */}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-5 space-y-2">
                  <div className="text-sm font-semibold text-white">BuildConfig Secret Injection</div>
                  <p className="text-xs leading-relaxed text-zinc-400">
                    TELEGRAM_BOT_TOKEN, TELEGRAM_CHAT_ID, and optional ADMIN_* overrides load at
                    build time via Secrets Gradle Plugin from .env or GitHub Actions secrets.
                  </p>
                </div>
                <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-5 space-y-2">
                  <div className="text-sm font-semibold text-white">PBKDF2 &amp; 30s Lockout</div>
                  <p className="text-xs leading-relaxed text-zinc-400">
                    AdminAuthManager hashes passwords and security answers with 120,000-round
                    PBKDF2WithHmacSHA256 + SecureRandom salts and enforces a 5-attempt / 30s lockout.
                  </p>
                </div>
              </div>
            </div>
          </div>
        )}

        {section === 'ARCHITECTURE' && (
          <div className="space-y-8 max-w-4xl">
            <div className="space-y-2 border-b border-zinc-900 pb-6">
              <h1 className="font-display text-3xl font-bold text-white">Android Architecture</h1>
              <p className="text-sm text-zinc-400">
                Package <span className="font-mono text-zinc-200">com.brootp.app</span> · Min SDK 26 · Target SDK 35
              </p>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
              <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-5 space-y-2">
                <div className="flex items-center gap-2 text-sm font-semibold text-white">
                  <ShieldCheck className="h-4 w-4" />
                  <span>1. Secrets &amp; Security</span>
                </div>
                <ul className="space-y-1.5 text-xs text-zinc-400 list-disc pl-4">
                  <li>Secrets Gradle Plugin reads .env with empty defaults in secrets.defaults.properties.</li>
                  <li>Telegram Bot Token and Chat ID stay strictly in BuildConfig, never rendered in Compose UI.</li>
                  <li>AdminAuthManager supports BuildConfig overrides or SecureRandom + PBKDF2WithHmacSHA256 setup.</li>
                </ul>
              </div>

              <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-5 space-y-2">
                <div className="text-sm font-semibold text-white">2. Local Persistence (Room + DataStore)</div>
                <ul className="space-y-1.5 text-xs text-zinc-400 list-disc pl-4">
                  <li>BroOtpDatabase stores forwarded_messages and connected_devices tables.</li>
                  <li>RelayPreferences persists filter modes, keyword sets, blocked senders, and migratedChatId.</li>
                  <li>No Google account or email sign-in required anywhere in the User Panel.</li>
                </ul>
              </div>

              <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-5 space-y-2">
                <div className="text-sm font-semibold text-white">3. Telegram Supergroup Auto-Migration</div>
                <ul className="space-y-1.5 text-xs text-zinc-400 list-disc pl-4">
                  <li>TelegramGatewayClient formats escaped HTML with sender, SIM label, OTP code, and body.</li>
                  <li>Detects HTTP 400 migrate_to_chat_id (-100…) responses on group upgrades.</li>
                  <li>Persists the new supergroup Chat ID to DataStore and immediately retries delivery.</li>
                </ul>
              </div>

              <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-5 space-y-2">
                <div className="text-sm font-semibold text-white">4. Foreground Service &amp; Heartbeat</div>
                <ul className="space-y-1.5 text-xs text-zinc-400 list-disc pl-4">
                  <li>SmsBroadcastReceiver intercepts SMS_RECEIVED PDUs with goAsync().</li>
                  <li>SmsRelayService runs with foregroundServiceType=&quot;dataSync&quot; and 30s heartbeat updates.</li>
                  <li>BootCompletedReceiver resumes the relay automatically after device restart.</li>
                </ul>
              </div>
            </div>
          </div>
        )}

        {section === 'SOURCE' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <div className="lg:col-span-4 rounded-2xl border border-zinc-800 bg-zinc-950 p-3 max-h-[680px] overflow-y-auto space-y-1">
              <div className="px-2 py-1.5 text-xs font-semibold text-zinc-400">
                Project Files ({sourcePaths.length})
              </div>
              {sourcePaths.map((p) => (
                <button
                  key={p}
                  type="button"
                  onClick={() => setSelectedFile(p)}
                  className={`w-full flex items-center gap-2 rounded-xl px-2.5 py-2 text-left font-mono text-xs transition-colors ${
                    selectedFile === p
                      ? 'bg-white text-black font-medium'
                      : 'text-zinc-300 hover:bg-zinc-900'
                  }`}
                >
                  <FileCode2 className="h-3.5 w-3.5 shrink-0" />
                  <span className="truncate">{p.replace(/^\//, '')}</span>
                </button>
              ))}
            </div>

            <div className="lg:col-span-8 rounded-2xl border border-zinc-800 bg-zinc-950 flex flex-col max-h-[680px]">
              <div className="flex items-center justify-between gap-4 border-b border-zinc-800 px-4 py-3">
                <span className="font-mono text-xs text-zinc-200 truncate">
                  {selectedFile.replace(/^\//, '')}
                </span>
                <button
                  type="button"
                  onClick={handleCopyFile}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-zinc-800 px-3 py-1 text-xs text-white hover:bg-zinc-900 shrink-0"
                >
                  {copiedSource ? (
                    <>
                      <Check className="h-3.5 w-3.5 text-emerald-400" />
                      Copied
                    </>
                  ) : (
                    <>
                      <Copy className="h-3.5 w-3.5" />
                      Copy File
                    </>
                  )}
                </button>
              </div>
              <pre className="flex-1 overflow-auto p-4 font-mono text-xs leading-relaxed text-zinc-200">
                <code>{rawAppSources[selectedFile] || ''}</code>
              </pre>
            </div>
          </div>
        )}

        {section === 'WORKFLOW' && (
          <div className="max-w-4xl space-y-6">
            <div className="space-y-2 border-b border-zinc-900 pb-6">
              <h1 className="font-display text-3xl font-bold text-white">
                GitHub Actions CI/CD (.github/workflows/build-apk.yml)
              </h1>
              <p className="text-sm text-zinc-400">
                Injects secrets into a transient .env file, decodes your optional signing keystore,
                and publishes signed debug .apk and release .aab artifacts.
              </p>
            </div>

            <div className="rounded-2xl border border-zinc-800 bg-zinc-950 p-5 space-y-3">
              <div className="text-sm font-semibold text-white">Required &amp; Optional GitHub Secrets</div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 font-mono text-xs text-zinc-300">
                <div className="rounded-xl border border-zinc-800 bg-black p-3">
                  TELEGRAM_BOT_TOKEN (required)
                </div>
                <div className="rounded-xl border border-zinc-800 bg-black p-3">
                  TELEGRAM_CHAT_ID (required)
                </div>
                <div className="rounded-xl border border-zinc-800 bg-black p-3">
                  ADMIN_USER_ID / ADMIN_PASSWORD (optional)
                </div>
                <div className="rounded-xl border border-zinc-800 bg-black p-3">
                  SIGNING_KEYSTORE_BASE64 / KEY_ALIAS (optional)
                </div>
              </div>
            </div>

            <div className="rounded-2xl border border-zinc-800 bg-zinc-950 overflow-hidden">
              <pre className="p-4 overflow-x-auto font-mono text-xs leading-relaxed text-zinc-200">
                <code>{rawAppSources['/.github/workflows/build-apk.yml'] || ''}</code>
              </pre>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
