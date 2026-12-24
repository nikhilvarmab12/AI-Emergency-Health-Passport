import { useState } from "react";
import { Link } from "react-router-dom";
import {
    AlertTriangle,
    ArrowLeft,
    ClipboardList,
    HeartPulse,
    LoaderCircle,
    Pill,
    RefreshCw,
    ShieldCheck,
} from "lucide-react";
import { toast } from "react-hot-toast";
import AppLayout from "../../components/layout/AppLayout";
import aiService from "../../services/aiService";

const AIHealthSummary = () => {
    const [loading, setLoading] = useState(false);
    const [summary, setSummary] = useState(null);
    const [error, setError] = useState("");

    const generateSummary = async () => {
        setLoading(true);
        setError("");

        try {
            const response =
                await aiService.generateHealthSummary();

            setSummary(response);

            toast.success("Health summary generated successfully.");

        } catch (requestError) {
            const message =
                requestError?.response?.data?.message ||
                "Unable to generate the health summary. Please complete your health profile first.";
            setError(message);
            toast.error(message);

        } finally {
            setLoading(false);
        }
    };

    return (
        <AppLayout title="Health summary">
            <div className="space-y-6">
                <header className="relative overflow-hidden rounded-3xl border border-teal-900 bg-gradient-to-br from-teal-950 via-teal-900 to-slate-900 p-6 text-white shadow-sm sm:p-8">
                    <div className="relative flex flex-col gap-5 sm:flex-row sm:items-end sm:justify-between">
                        <div className="max-w-3xl">
                            <Link
                                to="/dashboard"
                                className="mb-4 inline-flex min-h-10 items-center gap-2 text-sm font-medium text-teal-100 transition hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white"
                            >
                                <ArrowLeft size={16} />
                                Dashboard
                            </Link>
                            <p className="text-xs font-semibold uppercase tracking-[0.16em] text-teal-200">
                                Rule-based decision support
                            </p>
                            <h2 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">
                                Emergency health summary
                            </h2>
                            <p className="mt-3 text-sm leading-6 text-teal-50/90 sm:text-base">
                                Organize information from your saved health profile for quick review. This summary does not provide a diagnosis or treatment advice.
                            </p>
                        </div>
                        <button
                            type="button"
                            onClick={generateSummary}
                            disabled={loading}
                            aria-busy={loading}
                            className="inline-flex min-h-11 shrink-0 items-center justify-center gap-2 rounded-xl bg-white px-4 py-2.5 text-sm font-semibold text-teal-900 transition hover:bg-teal-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white focus-visible:ring-offset-2 focus-visible:ring-offset-teal-900 disabled:cursor-wait disabled:opacity-60"
                        >
                            {loading ? <LoaderCircle className="animate-spin" size={17} /> : <RefreshCw size={17} />}
                            {loading ? "Preparing summary…" : summary ? "Refresh summary" : "Generate summary"}
                        </button>
                    </div>
                </header>

                {error && (
                    <section role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 p-5 text-rose-900 shadow-sm">
                        <div className="flex items-start gap-3">
                            <AlertTriangle className="mt-0.5 shrink-0 text-rose-700" size={19} />
                            <div>
                                <h3 className="font-semibold">Summary could not be generated</h3>
                                <p className="mt-1 text-sm leading-6">{error}</p>
                                <button
                                    type="button"
                                    onClick={generateSummary}
                                    disabled={loading}
                                    className="mt-3 inline-flex min-h-10 items-center gap-2 rounded-lg border border-rose-300 bg-white px-3 text-sm font-semibold text-rose-900 transition hover:bg-rose-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-600 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-60"
                                >
                                    <RefreshCw size={15} />
                                    Try again
                                </button>
                            </div>
                        </div>
                    </section>
                )}

                {/* Introduction */}
                {!summary && !loading && !error && (
                    <section className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center shadow-sm sm:p-10">
                        <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-teal-50 text-teal-800">
                            <ClipboardList size={23} />
                        </div>
                        <h3 className="mt-4 text-lg font-semibold text-slate-900">
                            No summary generated yet
                        </h3>
                        <p className="mx-auto mt-2 max-w-lg text-sm leading-6 text-slate-600">
                            Generate a summary from your saved profile. You can leave unknown information blank.
                        </p>
                        <Link
                            to="/patient/profile"
                            className="mt-4 inline-flex min-h-10 items-center gap-2 font-semibold text-teal-800 hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600"
                        >
                            Review health profile
                        </Link>
                    </section>
                )}

                {/* Loading */}
                {loading && !summary && (
                    <section className="flex items-center gap-3 rounded-2xl border border-slate-200 bg-white p-5 text-sm text-slate-600 shadow-sm" aria-live="polite">
                        <LoaderCircle className="animate-spin text-teal-700" size={18} />
                        Preparing information from your health profile…
                    </section>
                )}

                {/* Summary result */}
                {summary && (
                    <div className="space-y-6">

                        {/* Patient Overview */}
                        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
                            <div className="flex flex-col gap-5 sm:flex-row sm:items-center sm:justify-between">
                                <div>
                                    <p className="text-sm font-medium text-slate-500">
                                        Patient
                                    </p>
                                    <h3 className="mt-1 text-2xl font-bold tracking-tight text-slate-900">
                                        {summary.patientName || "Patient"}
                                    </h3>
                                </div>
                                <div className="grid grid-cols-2 gap-3">
                                    <div className="rounded-xl border border-slate-200 px-4 py-3">
                                        <p className="text-xs font-medium text-slate-500">
                                            Blood Group
                                        </p>
                                        <p className="mt-1 text-lg font-bold text-slate-900">
                                            {summary.bloodGroup || "Not available"}
                                        </p>
                                    </div>
                                    <div className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-3 text-slate-700">
                                        <p className="text-xs font-medium">Available information</p>
                                        <p className="mt-1 font-bold">Rule-based organization</p>
                                        <p className="mt-1 text-xs">Not a clinical assessment or triage decision.</p>
                                    </div>
                                </div>
                            </div>
                        </section>

                        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
                            <div className="mb-3 flex items-center gap-2 text-teal-800">
                                <HeartPulse size={20} />
                                <h3 className="text-lg font-semibold text-slate-900">
                                    Health summary
                                </h3>
                            </div>
                            <p className="leading-7 text-slate-700">
                                {summary.summary || "No summary information is available."}
                            </p>
                        </section>

                        {/* Critical Alerts */}
                        <SummaryList
                            title="Important recorded health information"
                            icon={AlertTriangle}
                            items={summary.criticalAlerts}
                            emptyMessage="No important recorded health information identified."
                        />

                        <div className="grid gap-6 md:grid-cols-2">
                            <SummaryList
                                title="Medical conditions"
                                icon={HeartPulse}
                                items={summary.medicalConditions}
                                emptyMessage="No medical conditions recorded."
                            />
                            <SummaryList
                                title="Current medications"
                                icon={Pill}
                                items={summary.currentMedications}
                                emptyMessage="No current medications recorded."
                            />
                        </div>

                        {/* Information checks */}
                        <SummaryList
                            title="Information checks"
                            icon={ShieldCheck}
                            items={summary.emergencyRecommendations}
                            emptyMessage="No additional information checks available."
                        />

                        {/* Disclaimer */}
                        <div className="rounded-2xl border border-amber-200 bg-amber-50 p-5 text-amber-950">
                            <h3 className="font-semibold">
                                Important information
                            </h3>
                            <p className="mt-2 text-sm leading-6 text-amber-900">
                                {summary.disclaimer || "This automated, rule-based summary organizes available records. It is not a clinical assessment, diagnosis, triage decision, or treatment recommendation."}
                            </p>
                        </div>
                    </div>
                )}

            </div>
        </AppLayout>
    );
};


const SummaryList = ({
    title,
    icon: Icon,
    items,
    emptyMessage,
}) => {

    return (
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
            <div className="mb-4 flex items-center gap-3">
                <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-teal-50 text-teal-800">
                    <Icon size={19} />
                </span>
                <h3 className="text-lg font-semibold text-slate-900">
                    {title}
                </h3>
            </div>

            {items && items.length > 0 ? (
                <ul className="space-y-3">
                    {items.map((item, index) => (
                        <li
                            key={`${item}-${index}`}
                            className="break-words rounded-xl border border-slate-200 bg-slate-50 p-3 text-sm leading-6 text-slate-700"
                        >
                            {item}
                        </li>
                    ))}
                </ul>
            ) : (
                <p className="rounded-xl bg-slate-50 px-4 py-3 text-sm text-slate-600">
                    {emptyMessage}
                </p>
            )}
        </section>
    );
};


export default AIHealthSummary;