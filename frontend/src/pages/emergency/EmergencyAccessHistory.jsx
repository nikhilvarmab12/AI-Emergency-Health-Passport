import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { AlertTriangle, ArrowLeft, History, LoaderCircle, RefreshCw, ShieldCheck } from "lucide-react";
import AppLayout from "../../components/layout/AppLayout";
import emergencyService from "../../services/emergencyService";

const EmergencyAccessHistory = () => {
    const [history, setHistory] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const loadHistory = useCallback(async () => {
        try {
            const response = await Promise.resolve().then(() =>
                emergencyService.getAccessHistory()
            );
            setHistory(response);
            setError("");
        } catch (requestError) {
            setError(
                requestError?.response?.data?.message ||
                "Unable to load emergency access history."
            );
        } finally {
            setLoading(false);
        }
    }, []);

    const refreshHistory = () => {
        setLoading(true);
        setError("");
        void loadHistory();
    };

    useEffect(() => {
        let isMounted = true;
        Promise.resolve().then(() => {
            if (isMounted) {
                void loadHistory();
            }
        });

        return () => {
            isMounted = false;
        };
    }, [loadHistory]);

    const formatDate = (dateValue) => {
        if (!dateValue) {
            return "Not available";
        }
        return new Date(dateValue).toLocaleString();
    };

    return (
        <AppLayout title="Emergency access history">
            <div className="space-y-6">
                <header className="relative overflow-hidden rounded-3xl border border-teal-900 bg-gradient-to-br from-teal-950 via-teal-900 to-slate-900 p-6 text-white shadow-sm sm:p-8">
                    <div className="relative flex flex-col gap-5 sm:flex-row sm:items-end sm:justify-between">
                        <div>
                            <Link
                                to="/dashboard"
                                className="mb-4 inline-flex min-h-10 items-center gap-2 text-sm font-medium text-teal-100 transition hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white"
                            >
                                <ArrowLeft size={16} />
                                Dashboard
                            </Link>
                            <p className="text-xs font-semibold uppercase tracking-[0.16em] text-teal-200">
                                Emergency access
                            </p>
                            <h2 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">
                                Access history
                            </h2>
                            <p className="mt-2 max-w-2xl text-sm leading-6 text-teal-50/90 sm:text-base">
                                Review recorded activity for your Emergency Health Passport.
                            </p>
                        </div>
                        <button
                            type="button"
                            onClick={refreshHistory}
                            disabled={loading}
                            aria-label="Refresh access history"
                            className="inline-flex min-h-11 items-center justify-center gap-2 self-start rounded-lg border border-white/20 px-4 text-sm font-semibold text-white transition hover:bg-white/10 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white disabled:cursor-wait disabled:opacity-60 sm:self-auto"
                        >
                            <RefreshCw className={loading ? "animate-spin" : ""} size={16} />
                            Refresh
                        </button>
                    </div>
                </header>

                {loading ? (
                    <section className="flex items-center gap-3 rounded-2xl border border-slate-200 bg-white p-6 text-sm text-slate-600 shadow-sm" aria-live="polite">
                        <LoaderCircle className="animate-spin text-teal-700" size={18} />
                        Loading access history…
                    </section>
                ) : error ? (
                    <section role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 p-5 text-rose-900 shadow-sm">
                        <div className="flex items-start gap-3">
                            <AlertTriangle className="mt-0.5 shrink-0 text-rose-700" size={19} />
                            <div>
                                <h3 className="font-semibold">Access history could not be loaded</h3>
                                <p className="mt-1 text-sm leading-6">{error}</p>
                                <button
                                    type="button"
                                    onClick={refreshHistory}
                                    className="mt-3 inline-flex min-h-10 items-center gap-2 rounded-lg border border-rose-300 bg-white px-3 text-sm font-semibold text-rose-900 transition hover:bg-rose-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-600 focus-visible:ring-offset-2"
                                >
                                    <RefreshCw size={15} />
                                    Try again
                                </button>
                            </div>
                        </div>
                    </section>
                ) : history.length === 0 ? (
                    <section className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center shadow-sm sm:p-10">
                        <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-slate-100 text-slate-600">
                            <History size={23} />
                        </div>
                        <h3 className="mt-4 text-lg font-semibold text-slate-900">
                            No access events recorded
                        </h3>
                        <p className="mx-auto mt-2 max-w-lg text-sm leading-6 text-slate-600">
                            Emergency Passport activity will appear here when an event is recorded.
                        </p>
                    </section>
                ) : (
                    <section className="space-y-3">
                        <div className="flex items-center gap-3">
                            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-teal-50 text-teal-800">
                                <History size={19} />
                            </div>
                            <div>
                                <h3 className="font-semibold text-slate-900">Recorded events</h3>
                                <p className="text-sm text-slate-500">{history.length} event{history.length === 1 ? "" : "s"}</p>
                            </div>
                        </div>

                        <div className="space-y-3">
                            {history.map((log) => (
                                <article
                                    key={log.id}
                                    className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5"
                                >
                                    <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                                        <div className="flex min-w-0 items-start gap-3">
                                            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-slate-50 text-teal-800">
                                                <ShieldCheck size={19} />
                                            </span>
                                            <div className="min-w-0">
                                                <h4 className="break-words font-semibold text-slate-900">
                                                    {log.accessType === "PASSPORT_VIEWED"
                                                        ? "Emergency Passport viewed"
                                                        : log.accessType}
                                                </h4>
                                                <p className="mt-1 text-sm text-slate-500">
                                                    {formatDate(log.accessedAt)}
                                                </p>
                                            </div>
                                        </div>
                                        <span
                                            className={`inline-flex min-h-8 w-fit items-center rounded-full px-3 py-1 text-xs font-semibold ${
                                                log.success
                                                    ? "bg-emerald-50 text-emerald-800 ring-1 ring-inset ring-emerald-200"
                                                    : "bg-rose-50 text-rose-800 ring-1 ring-inset ring-rose-200"
                                            }`}
                                        >
                                            {log.success ? "Successful" : "Failed"}
                                        </span>
                                    </div>
                                </article>
                            ))}
                        </div>
                    </section>
                )}
            </div>
        </AppLayout>
    );
};

export default EmergencyAccessHistory;