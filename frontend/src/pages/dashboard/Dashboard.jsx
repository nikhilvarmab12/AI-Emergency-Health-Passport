import { useEffect, useState } from "react";
import AppLayout from "../../components/layout/AppLayout";
import patientService from "../../services/patientService";
import emergencyService from "../../services/emergencyService";
import documentService from "../../services/documentService";
import DashboardHero from "./dashboard/DashboardHero";
import ProfileCompletion from "./dashboard/ProfileCompletion";
import EmergencyReadiness from "./dashboard/EmergencyReadiness";
import RecentActivity from "./dashboard/RecentActivity";
import { ArrowRight, ClipboardList, FileText, HeartPulse, QrCode, Upload } from "lucide-react";
import { Link } from "react-router-dom";

const quickActions = [
    { label: "Health Profile", detail: "View or update your information", to: "/patient/profile", icon: HeartPulse },
    { label: "Medical Records", detail: "Open structured health records", to: "/patient/records", icon: ClipboardList },
    { label: "Upload Medical Documents", detail: "Add a medical report", to: "/patient/documents", icon: Upload },
    { label: "Emergency QR", detail: "View or manage emergency access", to: "/emergency/qr", icon: QrCode },
];

const Dashboard = () => {

    const [profile, setProfile] = useState(null);
    const [history, setHistory] = useState([]);
    const [records, setRecords] = useState([]);
    const [documents, setDocuments] = useState([]);
    const [loading, setLoading] = useState(true);
    const [profileError, setProfileError] = useState("");
    const [historyError, setHistoryError] = useState("");
    const [recordsError, setRecordsError] = useState("");
    const [documentsError, setDocumentsError] = useState("");
    const pendingReviewCount = documents.filter(
        (document) => document.status === "REVIEW_REQUIRED"
    ).length;

    useEffect(() => {
        const loadDashboard = async () => {
            const [profileResult, historyResult, recordsResult, documentsResult] = await Promise.allSettled([
                patientService.getProfile(),
                emergencyService.getAccessHistory(),
                patientService.getMedicalHistory(),
                documentService.list(),
            ]);

            if (profileResult.status === "fulfilled") {
                setProfile(profileResult.value);
            } else if (profileResult.reason?.response?.status !== 404) {
                setProfileError(
                    profileResult.reason?.response?.data?.message ||
                    "Your health profile could not be loaded."
                );
            }

            if (historyResult.status === "fulfilled") {
                setHistory(historyResult.value);
            } else {
                setHistoryError(
                    historyResult.reason?.response?.data?.message ||
                    "Emergency access history could not be loaded."
                );
            }

            if (recordsResult.status === "fulfilled") setRecords(recordsResult.value || []);
            else setRecordsError(recordsResult.reason?.response?.data?.message || "Health records could not be loaded.");

            if (documentsResult.status === "fulfilled") setDocuments(documentsResult.value || []);
            else setDocumentsError("Medical document status could not be loaded.");

            setLoading(false);
        };

        loadDashboard();
    }, []);

    return (
        <AppLayout title="Dashboard">

            <div className="space-y-6">

                <DashboardHero profile={profile} loading={loading} error={profileError} />

                <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
                    <div className="mb-4">
                        <h2 className="text-lg font-semibold text-slate-900">Quick actions</h2>
                        <p className="mt-1 text-sm text-slate-600">Go directly to the information or tools you use most.</p>
                    </div>
                    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
                        {quickActions.map(({ label, detail, to, icon: Icon }) => <Link
                            key={to}
                            to={to}
                            className="group flex min-h-24 items-center gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4 transition hover:border-teal-200 hover:bg-teal-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2"
                        >
                            <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-white text-teal-800 shadow-sm transition group-hover:bg-teal-100"><Icon size={20} /></span>
                            <span className="min-w-0">
                                <span className="block font-semibold text-slate-900">{label}</span>
                                <span className="mt-1 block text-sm leading-5 text-slate-600">{detail}</span>
                            </span>
                            <ArrowRight className="ml-auto shrink-0 text-slate-400 transition group-hover:translate-x-0.5 group-hover:text-teal-800" size={17} />
                        </Link>)}
                    </div>
                </section>

                <div className="grid gap-6 xl:grid-cols-2">
                    <ProfileCompletion
                        profile={profile}
                        loading={loading}
                        error={profileError}
                    />

                    <EmergencyReadiness
                        profile={profile}
                        loading={loading}
                        error={profileError}
                    />
                </div>

                <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:flex sm:items-center sm:justify-between sm:gap-4">
                    <div>
                        <h2 className="font-semibold text-slate-900">Medical documents</h2>
                        {loading ? <p className="mt-1 text-sm text-slate-600">Loading document status…</p>
                            : documentsError ? <p role="alert" className="mt-1 text-sm text-rose-800">Document status is unavailable.</p>
                                : documents.length === 0 ? <p className="mt-1 text-sm text-slate-600">No documents uploaded yet.</p>
                                    : <p className="mt-1 text-sm text-slate-600">{documents.length} saved document{documents.length === 1 ? "" : "s"}{pendingReviewCount > 0 ? ` · ${pendingReviewCount} need review` : ""}</p>}
                    </div>
                    <Link to="/patient/documents" className="mt-3 inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-teal-200 px-4 py-2 text-sm font-semibold text-teal-900 transition hover:bg-teal-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 sm:mt-0"><FileText size={16} /> {pendingReviewCount > 0 ? `Review ${pendingReviewCount} pending` : "Open documents"}</Link>
                </section>

                <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                    <div className="flex items-center justify-between gap-4"><div><h2 className="text-lg font-semibold text-slate-900">Recent health records</h2><p className="mt-1 text-sm text-slate-500">Patient-entered and patient-approved information, organized by category.</p></div><FileText className="text-teal-700" /></div>
                    {loading ? <div className="mt-5 animate-pulse rounded-xl bg-slate-50 p-5 text-sm text-slate-500" aria-live="polite">Loading records…</div>
                        : recordsError ? <p role="alert" className="mt-5 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900">{recordsError}</p>
                            : records.length === 0 ? <p className="mt-5 rounded-xl border border-dashed border-slate-300 bg-slate-50 p-4 text-sm leading-5 text-slate-600">No structured health records yet. Profile summaries remain available in your Health Profile; blank fields are not negative findings.</p>
                                : <div className="mt-5 divide-y divide-slate-100">{records.slice(0, 4).map((record) => {
                                    const sourceLabel = record.source === "DOCUMENT_APPROVED"
                                        ? record.sourceDocumentId
                                            ? `Document-approved · unchanged (source #${record.sourceDocumentId})`
                                            : "Document-approved · unchanged (original source unavailable)"
                                        : record.source === "DOCUMENT_APPROVED_EDITED"
                                            ? record.sourceDocumentId
                                                ? `Document-derived · edited by patient (original source #${record.sourceDocumentId})`
                                                : "Document-derived · edited by patient (original source unavailable)"
                                        : record.source === "PATIENT_ENTERED"
                                            ? "Patient-entered information"
                                            : "Source not provided";

                                    return <div key={record.id} className="flex flex-col gap-2 py-3 sm:flex-row sm:items-center sm:justify-between">
                                        <div className="min-w-0">
                                            <p className="break-words font-medium text-slate-800">{record.name}</p>
                                            <p className="text-sm capitalize text-slate-500">{record.category?.toLowerCase().replaceAll("_", " ") || "Health record"}{record.eventDate ? ` · ${new Date(`${record.eventDate}T00:00:00`).toLocaleDateString()}` : ""}</p>
                                            <div className="mt-1 flex flex-wrap items-center gap-2">
                                                <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${record.source === "DOCUMENT_APPROVED" || record.source === "DOCUMENT_APPROVED_EDITED" ? "bg-teal-50 text-teal-900" : "bg-slate-100 text-slate-700"}`}>{sourceLabel}</span>
                                                {record.sourceDocumentId && <Link to={`/patient/documents/${record.sourceDocumentId}/review`} className="inline-flex min-h-9 items-center text-xs font-semibold text-teal-800 underline underline-offset-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600">View source</Link>}
                                            </div>
                                        </div>
                                    </div>;
                                })}</div>}
                    <Link to="/patient/records" className="mt-3 inline-flex min-h-10 items-center gap-1 rounded-lg px-2 text-sm font-semibold text-teal-800 transition hover:bg-teal-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600">Open health records <ArrowRight size={15} /></Link>
                </section>

                <RecentActivity
                    history={history}
                    loading={loading}
                    error={historyError}
                />

            </div>

        </AppLayout>
    );
};

export default Dashboard;
