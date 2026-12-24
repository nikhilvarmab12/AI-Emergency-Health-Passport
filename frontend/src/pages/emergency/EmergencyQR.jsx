import { useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { toast } from "react-hot-toast";
import { useNavigate } from "react-router-dom";
import {
    ArrowLeft,
    ArrowUpRight,
    AlertTriangle,
    Copy,
    HeartPulse,
    LoaderCircle,
    QrCode,
    ShieldCheck,
    Zap,
} from "lucide-react";
import AppLayout from "../../components/layout/AppLayout";
import emergencyService from "../../services/emergencyService";

const EmergencyQR = () => {
    const navigate = useNavigate();

    const [qrData, setQrData] = useState(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    const generateQR = async () => {
        setLoading(true);
        setError("");

        try {
            const response = await emergencyService.generateQr();

            setQrData(response);

            toast.success(
                "Emergency QR generated successfully."
            );
        } catch (requestError) {
            const message =
                requestError?.response?.data?.message ||
                "Unable to generate emergency QR.";

            setError(message);
            toast.error(message);
        } finally {
            setLoading(false);
        }
    };

    const accessUrl = qrData
        ? `${window.location.origin}/emergency/access/${qrData.accessToken}`
        : "";

    const copyAccessUrl = async () => {
        try {
            await navigator.clipboard.writeText(accessUrl);

            toast.success("Emergency access link copied.");
        // eslint-disable-next-line no-unused-vars
        } catch (error) {
            toast.error("Unable to copy the access link.");
        }
    };

    const openEmergencyPassport = () => {
        if (accessUrl) {
            window.open(accessUrl, "_blank", "noopener,noreferrer");
        }
    };

    return (
        <AppLayout title="Emergency QR">
            <div className="space-y-6">
                <header className="relative overflow-hidden rounded-3xl border border-teal-900 bg-gradient-to-br from-teal-950 via-teal-900 to-slate-900 p-6 text-white shadow-sm sm:p-8">
                    <div className="relative flex flex-col gap-5 sm:flex-row sm:items-start sm:justify-between">
                        <div className="flex items-start gap-4">
                            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border border-white/15 bg-white/10 text-teal-100">
                                <QrCode size={22} />
                            </div>
                            <div className="max-w-3xl">
                                <p className="text-xs font-semibold uppercase tracking-[0.16em] text-teal-200">
                                    Secure emergency access
                                </p>
                                <h2 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">
                                    Emergency Health Passport
                                </h2>
                                <p className="mt-3 text-sm leading-6 text-teal-50/90 sm:text-base">
                                    Generate a secure QR code that lets emergency personnel access your critical medical information when you may be unable to communicate.
                                </p>
                            </div>
                        </div>
                        <button
                            type="button"
                            onClick={() => navigate("/dashboard")}
                            className="inline-flex min-h-11 shrink-0 items-center justify-center gap-2 self-start rounded-lg border border-white/20 px-4 text-sm font-semibold text-white transition hover:bg-white/10 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white focus-visible:ring-offset-2 focus-visible:ring-offset-teal-900"
                        >
                            <ArrowLeft size={16} />
                            Dashboard
                        </button>
                    </div>
                </header>

                {error && (
                    <div role="alert" className="flex items-start gap-3 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900">
                        <AlertTriangle className="mt-0.5 shrink-0 text-rose-700" size={18} />
                        <p>{error}</p>
                    </div>
                )}

                {!qrData ? (
                    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
                        <div className="grid gap-7 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.1fr)] lg:items-center">
                            <div>
                                <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-teal-50 text-teal-800">
                                    <QrCode size={24} />
                                </div>
                                <h3 className="mt-4 text-xl font-semibold tracking-tight text-slate-900">
                                    Create your emergency QR
                                </h3>
                                <p className="mt-2 max-w-xl text-sm leading-6 text-slate-600">
                                    Give responders a quick way to view essential health information. Your medical details remain available through the secure emergency access link.
                                </p>
                                <button
                                    type="button"
                                    onClick={generateQR}
                                    disabled={loading}
                                    aria-busy={loading}
                                    className="mt-5 inline-flex min-h-11 items-center justify-center gap-2 rounded-xl bg-teal-800 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-60"
                                >
                                    {loading ? <LoaderCircle className="animate-spin" size={17} /> : <QrCode size={17} />}
                                    {loading ? "Generating secure QR…" : "Generate emergency QR"}
                                </button>
                            </div>

                            <div className="grid gap-3 sm:grid-cols-3">
                                <SecurityItem
                                    icon={ShieldCheck}
                                    title="Secure"
                                    description="A unique access token protects your passport."
                                />
                                <SecurityItem
                                    icon={Zap}
                                    title="Fast"
                                    description="Critical information is easy to access."
                                />
                                <SecurityItem
                                    icon={HeartPulse}
                                    title="Emergency ready"
                                    description="Designed for urgent medical situations."
                                />
                            </div>
                        </div>
                    </section>
                ) : (
                    <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
                        <div className="flex flex-col gap-3 border-b border-emerald-100 bg-emerald-50/70 px-5 py-5 sm:flex-row sm:items-center sm:justify-between sm:px-6">
                            <div>
                                <h3 className="text-lg font-semibold tracking-tight text-slate-900">
                                    Emergency passport ready
                                </h3>
                                <p className="mt-1 text-sm text-slate-600">
                                    Your secure emergency access QR code has been generated.
                                </p>
                            </div>
                            <span className="inline-flex min-h-9 w-fit items-center gap-2 rounded-full border border-emerald-200 bg-white px-3 py-1 text-sm font-semibold text-emerald-800">
                                <ShieldCheck size={16} />
                                Access active
                            </span>
                        </div>

                        <div className="grid gap-6 p-5 sm:p-6 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)] lg:items-center">
                            <div className="flex justify-center rounded-2xl border border-slate-200 bg-slate-50 p-4 sm:p-6">
                                <QRCodeSVG
                                    value={accessUrl}
                                    size={280}
                                    level="H"
                                    includeMargin
                                    className="h-auto w-full max-w-[280px]"
                                />
                            </div>

                            <div>
                                <h4 className="text-lg font-semibold text-slate-900">
                                    Scan to access emergency information
                                </h4>
                                <p className="mt-2 text-sm leading-6 text-slate-600">
                                    Share this QR code only when emergency medical assistance is needed.
                                </p>

                                <div className="mt-5">
                                    <p className="text-sm font-semibold text-slate-700">
                                        Emergency access link
                                    </p>
                                    <p className="mt-2 break-all rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm leading-6 text-slate-700">
                                        {accessUrl}
                                    </p>
                                </div>

                                <div className="mt-4 grid gap-3 sm:grid-cols-2">
                                    <button
                                        type="button"
                                        onClick={copyAccessUrl}
                                        className="inline-flex min-h-11 items-center justify-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2"
                                    >
                                        <Copy size={17} />
                                        Copy access link
                                    </button>
                                    <button
                                        type="button"
                                        onClick={openEmergencyPassport}
                                        className="inline-flex min-h-11 items-center justify-center gap-2 rounded-xl bg-teal-800 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2"
                                    >
                                        Open passport
                                        <ArrowUpRight size={17} />
                                    </button>
                                </div>

                                <div className="mt-6 border-t border-slate-100 pt-5">
                                    <p className="text-sm text-slate-600">
                                        Need to create a new emergency access token?
                                    </p>
                                    <button
                                        type="button"
                                        onClick={generateQR}
                                        disabled={loading}
                                        aria-busy={loading}
                                        className="mt-3 inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-60"
                                    >
                                        {loading && <LoaderCircle className="animate-spin" size={16} />}
                                        {loading ? "Generating…" : "Generate new QR"}
                                    </button>
                                </div>
                            </div>
                        </div>
                    </section>
                )}

                <div className="flex items-start gap-3 rounded-xl border border-slate-200 bg-white p-4 text-xs leading-5 text-slate-600 shadow-sm">
                    <ShieldCheck className="mt-0.5 shrink-0 text-teal-800" size={17} />
                    <p>
                        This Emergency Health Passport contains sensitive medical information. Share the QR code only when necessary for emergency medical assistance.
                    </p>
                </div>
            </div>
        </AppLayout>
    );
};

const SecurityItem = ({ icon: Icon, title, description }) => {
    return (
        <div className="rounded-xl border border-slate-200 bg-slate-50 p-4 sm:p-5">
            <div className="mb-3 flex h-10 w-10 items-center justify-center rounded-lg bg-white text-teal-800 shadow-sm">
                <Icon size={20} aria-hidden="true" />
            </div>
            <h4 className="font-semibold text-slate-900">{title}</h4>
            <p className="mt-1 text-sm leading-5 text-slate-600">{description}</p>
        </div>
    );
};

export default EmergencyQR;