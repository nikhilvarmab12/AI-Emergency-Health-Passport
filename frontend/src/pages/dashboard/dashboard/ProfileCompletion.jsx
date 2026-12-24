import { AlertTriangle, ArrowRight, CheckCircle2, ClipboardList, CircleHelp, LoaderCircle } from "lucide-react";
import { useNavigate } from "react-router-dom";
import { getBloodGroupChecklistStatus } from "./profileCompletionStatus";

const hasValue = (value) =>
    value !== null && value !== undefined && String(value).trim() !== "";

const ProfileCompletion = ({ profile, loading, error }) => {
    const navigate = useNavigate();
    const contactDetails = [
        profile?.emergencyContactName,
        profile?.emergencyContactRelation,
        profile?.emergencyContactPhone,
    ].filter(hasValue).join(" · ");
    const contactHasName = hasValue(profile?.emergencyContactName);
    const contactHasPhone = hasValue(profile?.emergencyContactPhone);
    const profileDetails = [
        {
            label: "Blood group",
            value: profile?.bloodGroup,
            sourceDocumentId: profile?.bloodGroupSourceDocumentId,
            status: getBloodGroupChecklistStatus(profile?.bloodGroup),
        },
        { label: "Allergies", value: profile?.allergies },
        { label: "Current medications", value: profile?.currentMedications },
        { label: "Chronic conditions", value: profile?.chronicDiseases },
        {
            label: "Primary emergency contact",
            value: contactDetails,
            status: !hasValue(contactDetails)
                ? "Not provided"
                : contactHasName && contactHasPhone
                    ? "Provided"
                    : "Needs attention",
        },
    ];
    const missing = profileDetails
        .filter(({ value, status }) => status !== "Provided" && (status || !hasValue(value)))
        .map(({ label }) => label);

    return (
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
            <div className="flex items-start justify-between gap-4">
                <div className="flex gap-3">
                    <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-teal-50 text-teal-700">
                        <ClipboardList className="h-5 w-5" />
                    </div>
                    <div>
                        <h2 className="font-semibold text-slate-900">Health profile checklist</h2>
                        <p className="mt-1 text-sm leading-5 text-slate-600">
                            Check what is recorded and what may need updating.
                        </p>
                    </div>
                </div>
                {!loading && !error && profile && (
                    <span className="shrink-0 rounded-full bg-teal-50 px-3 py-1 text-xs font-semibold text-teal-800">
                        Profile saved
                    </span>
                )}
            </div>

            {loading ? (
                <div className="mt-5 flex items-center gap-2 rounded-xl bg-slate-50 p-4 text-sm text-slate-600" aria-live="polite">
                    <LoaderCircle className="animate-spin text-teal-700" size={17} />
                    Loading profile details…
                </div>
            ) : error ? (
                <div role="alert" className="mt-5 flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-950">
                    <AlertTriangle className="mt-0.5 shrink-0 text-amber-800" size={18} />
                    <p>{error} Profile details are unavailable; check your Health Profile directly.</p>
                </div>
            ) : !profile ? (
                <div className="mt-5 rounded-xl border border-dashed border-slate-300 bg-slate-50 p-4">
                    <p className="font-medium text-slate-800">No saved health profile was found.</p>
                    <p className="mt-1 text-sm leading-5 text-slate-600">Create a profile and add information you know. Leave unknown fields blank.</p>
                </div>
            ) : (
                <div className="mt-5">
                    <div className="grid gap-3 sm:grid-cols-2">
                        {profileDetails.map(({ label, value, sourceDocumentId, status }) => {
                            const provided = hasValue(value);
                            const fieldStatus = status || (provided ? "Provided" : "Not provided");

                            return <div key={label} className="rounded-xl border border-slate-200 bg-slate-50 p-3.5">
                                <div className="flex items-start justify-between gap-2">
                                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p>
                                    <span className={`inline-flex shrink-0 items-center gap-1 rounded-full px-2 py-1 text-[11px] font-semibold ${fieldStatus === "Provided" ? "bg-emerald-50 text-emerald-800" : "bg-amber-50 text-amber-900"}`}>
                                        {fieldStatus === "Provided" ? <CheckCircle2 size={13} /> : fieldStatus === "Needs attention" ? <AlertTriangle size={13} /> : <CircleHelp size={13} />}
                                        {fieldStatus}
                                    </span>
                                </div>
                                <p className="mt-2 whitespace-pre-line break-words text-sm leading-5 text-slate-800">{provided ? value : "Not provided"}</p>
                                {sourceDocumentId && <button type="button" onClick={() => navigate(`/patient/documents/${sourceDocumentId}/review`)} className="mt-2 inline-flex min-h-9 items-center text-xs font-semibold text-teal-800 underline underline-offset-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600">Patient-approved · View source</button>}
                                {label === "Primary emergency contact" && <button type="button" onClick={() => navigate("/patient/emergency-contacts")} className="mt-2 inline-flex min-h-9 items-center text-xs font-semibold text-teal-800 underline underline-offset-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600">Manage contacts</button>}
                            </div>;
                        })}
                    </div>
                    <p className={`mt-4 rounded-xl p-3 text-sm leading-5 ${missing.length ? "bg-amber-50 text-amber-950" : "bg-teal-50 text-teal-950"}`}>
                        {missing.length
                            ? `Review: ${missing.join(", ")}. Add details if known; blank fields do not mean none.`
                            : "Information is present for each item in this checklist. Keep it current; this is not a medical safety assessment."}
                    </p>
                </div>
            )}

            <button
                type="button"
                onClick={() => navigate("/patient/profile")}
                className="mt-5 inline-flex min-h-11 items-center gap-2 rounded-lg px-2 text-sm font-semibold text-teal-800 transition hover:bg-teal-50 hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600"
            >
                {error ? "Open Health Profile" : profile ? "View or update Health Profile" : "Create Health Profile"}
                <ArrowRight className="h-4 w-4" />
            </button>
        </section>
    );
};

export default ProfileCompletion;
