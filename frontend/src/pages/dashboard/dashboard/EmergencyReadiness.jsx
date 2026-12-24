import { AlertTriangle, ArrowRight, LoaderCircle, QrCode, ShieldAlert } from "lucide-react";
import { Link } from "react-router-dom";

const EmergencyReadiness = ({ profile, loading, error }) => {
    const hasSavedProfile = Boolean(profile) && !error;

    return (
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
            <div className="flex items-start gap-3">
                <div className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${
                    hasSavedProfile ? "bg-teal-50 text-teal-800" : "bg-amber-50 text-amber-800"
                }`}>
                    {hasSavedProfile ? <QrCode className="h-5 w-5" /> : <ShieldAlert className="h-5 w-5" />}
                </div>
                <div>
                    <h2 className="font-semibold text-slate-900">Emergency QR next step</h2>
                    <p className="mt-1 text-sm leading-5 text-slate-600">
                        Manage the public emergency-access link from the QR page.
                    </p>
                </div>
            </div>

            {loading ? (
                <div className="mt-5 flex items-center gap-2 rounded-xl bg-slate-50 p-4 text-sm text-slate-600" aria-live="polite">
                    <LoaderCircle className="animate-spin text-teal-700" size={17} />
                    Checking whether a profile is available…
                </div>
            ) : error ? (
                <div role="alert" className="mt-5 flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-950">
                    <AlertTriangle className="mt-0.5 shrink-0" size={18} />
                    <p>Profile status is unavailable, so QR readiness cannot be confirmed. Open your Health Profile to review it.</p>
                </div>
            ) : hasSavedProfile ? (
                <div className="mt-5 rounded-xl border border-teal-100 bg-teal-50/70 p-4">
                    <p className="font-medium text-teal-950">A Health Profile is saved.</p>
                    <p className="mt-1 text-sm leading-5 text-teal-900">This dashboard does not check whether a QR is already active. Open QR management to view, generate, or refresh one.</p>
                </div>
            ) : (
                <div className="mt-5 rounded-xl border border-amber-200 bg-amber-50 p-4">
                    <p className="font-medium text-amber-950">No saved Health Profile was found.</p>
                    <p className="mt-1 text-sm leading-5 text-amber-900">Add the information you know before creating an emergency QR. Blank details remain unknown, not negative.</p>
                </div>
            )}

            <Link
                to={hasSavedProfile && !loading && !error ? "/emergency/qr" : "/patient/profile"}
                className="mt-5 inline-flex min-h-11 items-center gap-2 rounded-lg px-2 text-sm font-semibold text-teal-800 transition hover:bg-teal-50 hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600"
            >
                {hasSavedProfile && !loading && !error ? "Open QR management" : "View or create Health Profile"}
                <ArrowRight className="h-4 w-4" />
            </Link>
        </section>
    );
};

export default EmergencyReadiness;
