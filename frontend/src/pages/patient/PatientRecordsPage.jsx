import { useCallback, useEffect, useState } from "react";
import { ArrowLeft, CalendarDays, ClipboardPlus, Pencil, Phone, Plus, ShieldCheck, Trash2 } from "lucide-react";
import { Link } from "react-router-dom";
import { toast } from "react-hot-toast";
import AppLayout from "../../components/layout/AppLayout";
import patientService from "../../services/patientService";

const emptyForms = {
    history: { category: "ALLERGY", name: "", severity: "", description: "", dosage: "", frequency: "", labValue: "", unit: "", referenceRange: "", startDate: "", eventDate: "", provider: "", notes: "" },
    family: { memberName: "", relationship: "", dateOfBirth: "", bloodGroup: "", medicalConditions: "", allergies: "", notes: "" },
    contacts: { contactName: "", relationship: "", phoneNumber: "", email: "", primaryContact: false },
};

const pageDetails = {
    history: {
        title: "Medical history",
        description: "Record allergies, medications, conditions, and procedures in your own words.",
        fields: [
            { name: "category", label: "Record category", type: "select", required: true, options: [["ALLERGY", "Allergy"], ["MEDICATION", "Medication"], ["CONDITION", "Chronic condition"], ["SURGERY", "Surgery or procedure"], ["LAB_RESULT", "Laboratory result"]] },
            { name: "name", label: "Name", required: true, placeholder: "For example, medication or condition name" },
            { name: "severity", label: "Severity", placeholder: "Optional" },
            { name: "description", label: "Reaction or description", type: "textarea", wide: true },
            { name: "dosage", label: "Dosage" }, { name: "frequency", label: "Frequency" },
            { name: "labValue", label: "Lab value" }, { name: "unit", label: "Unit" }, { name: "referenceRange", label: "Reference range" },
            { name: "startDate", label: "Start date", type: "date" }, { name: "eventDate", label: "Diagnosis or procedure date", type: "date" },
            { name: "provider", label: "Hospital or provider" }, { name: "notes", label: "Additional notes", type: "textarea", wide: true },
        ],
        load: patientService.getMedicalHistory,
        create: patientService.createMedicalHistoryEntry,
        update: patientService.updateMedicalHistoryEntry,
        remove: patientService.deleteMedicalHistoryEntry,
    },
    family: {
        title: "Family records",
        description: "Manage family health information under your account. Family members do not need their own AI-EHP account.",
        fields: [
            { name: "memberName", label: "Family member name", required: true },
            { name: "relationship", label: "Relationship", required: true, placeholder: "For example, parent or sibling" },
            { name: "dateOfBirth", label: "Date of birth", type: "date" },
            { name: "bloodGroup", label: "Blood group", type: "select", options: [["", "Not recorded"], ["A+", "A+"], ["A-", "A-"], ["B+", "B+"], ["B-", "B-"], ["AB+", "AB+"], ["AB-", "AB-"], ["O+", "O+"], ["O-", "O-"], ["Unknown", "Unknown"]] },
            { name: "medicalConditions", label: "Relevant conditions", type: "textarea", wide: true },
            { name: "allergies", label: "Allergies", type: "textarea", wide: true },
            { name: "notes", label: "Additional notes", type: "textarea", wide: true },
        ],
        load: patientService.getFamilyHealth,
        create: patientService.createFamilyRecord,
        update: patientService.updateFamilyRecord,
        remove: patientService.deleteFamilyRecord,
    },
    contacts: {
        title: "Emergency contacts",
        description: "Choose a primary contact. The primary contact is also shown on your emergency passport.",
        fields: [
            { name: "contactName", label: "Contact name", required: true },
            { name: "relationship", label: "Relationship", required: true },
            { name: "phoneNumber", label: "Phone number", type: "tel", required: true, pattern: "[0-9+() -]{7,24}" },
            { name: "email", label: "Email", type: "email" },
            { name: "primaryContact", label: "Set as primary contact", type: "checkbox", wide: true },
        ],
        load: patientService.getEmergencyContacts,
        create: patientService.createEmergencyContact,
        update: patientService.updateEmergencyContact,
        remove: patientService.deleteEmergencyContact,
    },
};

const legacyFields = [
    ["Allergies", "allergies"], ["Current medications", "currentMedications"],
    ["Chronic conditions", "chronicDiseases"], ["Past surgeries", "previousSurgeries"],
];

function Field({ field, value, onChange }) {
    const common = {
        id: field.name,
        name: field.name,
        required: field.required,
        value: field.type === "checkbox" ? undefined : value ?? "",
        checked: field.type === "checkbox" ? Boolean(value) : undefined,
        onChange: (event) => onChange(field.name, field.type === "checkbox" ? event.target.checked : event.target.value),
        className: "mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm text-slate-900 outline-none transition focus-visible:border-teal-600 focus-visible:ring-2 focus-visible:ring-teal-100",
    };

    return (
        <div className={field.wide ? "sm:col-span-2" : ""}>
            {field.type === "checkbox" ? (
                <label className="inline-flex min-h-11 items-center gap-3 text-sm font-medium text-slate-700">
                    <input {...common} type="checkbox" className="h-4 w-4 accent-teal-700" />
                    {field.label}
                </label>
            ) : <label htmlFor={field.name} className="text-sm font-medium text-slate-700">{field.label}</label>}
            {field.type === "textarea" ? <textarea {...common} rows="3" /> : null}
            {field.type === "select" ? (
                <select {...common}>
                    {field.options.map(([option, label]) => <option key={option} value={option}>{label}</option>)}
                </select>
            ) : null}
            {!field.type || ["date", "tel", "email"].includes(field.type) ? (
                <input {...common} type={field.type || "text"} pattern={field.pattern} placeholder={field.placeholder} />
            ) : null}
        </div>
    );
}

const displayName = (mode, item) => mode === "family" ? item.memberName : mode === "contacts" ? item.contactName : item.name;
const displayType = (mode, item) => mode === "history" ? item.category?.toLowerCase() : mode === "family" ? item.relationship : item.relationship;
const asDate = (value) => value ? new Date(`${value}T00:00:00`).toLocaleDateString() : "";
const callHref = (phone) => {
    const normalized = String(phone ?? "").replace(/[\s()-]/g, "");
    return /^\+?\d{7,24}$/.test(normalized) ? `tel:${normalized}` : null;
};

export default function PatientRecordsPage({ mode }) {
    const recordsMode = mode === "records";
    const config = pageDetails[mode === "records" ? "history" : mode];
    const [items, setItems] = useState([]);
    const [profile, setProfile] = useState(null);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState("");
    const [itemsLoaded, setItemsLoaded] = useState(false);
    const [saving, setSaving] = useState(false);
    const [deletingId, setDeletingId] = useState(null);
    const [formOpen, setFormOpen] = useState(false);
    const [editing, setEditing] = useState(null);
    const [form, setForm] = useState({ ...emptyForms[mode === "records" ? "history" : mode] });

    const load = useCallback(async () => {
        setLoading(true);
        setLoadError("");
        setItemsLoaded(false);
        const results = await Promise.allSettled([
            config.load(),
            mode === "history" || recordsMode ? patientService.getProfile() : Promise.resolve(null),
        ]);
        if (results[0].status === "fulfilled") {
            setItems(results[0].value || []);
            setItemsLoaded(true);
        }
        else setLoadError(results[0].reason?.response?.data?.message || `Unable to load ${config.title.toLowerCase()}.`);
        if (results[1].status === "fulfilled") setProfile(results[1].value);
        else if (results[1].reason?.response?.status !== 404) {
            setLoadError((previous) => previous || "Some profile details could not be loaded.");
        }
        setLoading(false);
    }, [config, mode, recordsMode]);

    useEffect(() => {
        const timer = window.setTimeout(() => { void load(); }, 0);
        return () => window.clearTimeout(timer);
    }, [load]);

    const startNew = () => {
        setForm({ ...emptyForms[mode] });
        setEditing(null);
        setFormOpen(true);
    };

    const startEdit = (item) => {
        setForm(Object.fromEntries(Object.keys(emptyForms[mode]).map((key) => [key, item[key] ?? emptyForms[mode][key]])));
        setEditing(item);
        setFormOpen(true);
    };

    const handleChange = (name, value) => setForm((previous) => ({ ...previous, [name]: value }));

    const handleSubmit = async (event) => {
        event.preventDefault();
        setSaving(true);
        try {
            const payload = { ...form };
            for (const key of ["startDate", "eventDate", "dateOfBirth"]) if (!payload[key]) payload[key] = null;
            if (mode === "contacts" && !payload.email) payload.email = null;
            if (editing && editing.id != null) await config.update(editing.id, payload);
            else await config.create(payload);
            toast.success(`${config.title.replace(/s$/i, "")} saved.`);
            setFormOpen(false);
            setEditing(null);
            await load();
        } catch (error) {
            toast.error(error?.response?.data?.message || `Unable to save ${config.title.toLowerCase()}.`);
        } finally {
            setSaving(false);
        }
    };

    const handleDelete = async (item) => {
        const name = displayName(mode, item);
        const deleteMessage = mode === "family"
            ? `Remove ${name}'s family record?`
            : mode === "contacts"
                ? `Remove ${name}?${item.primaryContact && items.length > 1 ? " Another saved contact will become primary automatically." : item.primaryContact ? " This will clear the primary contact from your emergency passport." : ""}`
                : "Remove this health history entry?";
        if (!window.confirm(deleteMessage)) return;
        setDeletingId(item.id ?? "legacy-contact");
        try {
            await config.remove(item.id ?? 0);
            toast.success("Entry removed.");
            await load();
        } catch (error) {
            toast.error(error?.response?.data?.message || "Unable to remove this entry.");
        } finally {
            setDeletingId(null);
        }
    };

    const heading = recordsMode ? "Health records" : config.title;
    const entryLabel = mode === "family" ? "family member" : mode === "contacts" ? "emergency contact" : "health record";
    const addLabel = mode === "family" ? "Add family member" : mode === "contacts" ? "Add contact" : "Add entry";
    const formDescription = mode === "family"
        ? "Family information is saved under your account. Leave unknown fields blank; blank does not mean none."
        : mode === "contacts"
            ? "The server maintains the primary contact and syncs it to your Health Profile and emergency passport. The first saved contact becomes primary automatically."
            : "Information entered here is labeled as patient-entered. Leave unknown fields blank; blank does not mean none.";
    const emptyTitle = mode === "family" ? "No family records yet" : mode === "contacts" ? "No emergency contacts yet" : "Nothing recorded here yet";
    const emptyDescription = mode === "family"
        ? "Add a family member's health information to keep it organized under your account."
        : mode === "contacts"
            ? "Add someone you trust. Your first saved contact will become primary automatically."
            : "Add information when you are ready. Leave unknown fields blank; blank does not mean none.";
    const listTitle = recordsMode ? "Recorded health information" : mode === "history" ? "Structured entries" : mode === "family" ? "Family members" : "Emergency contacts";
    const subheading = recordsMode
            ? "A read-only view of your structured health entries and profile summary. Each structured entry shows its source when available; document suggestions appear here only after you approve them."
            : mode === "history"
                ? `${config.description} These entries remain separate from your high-level Health Profile summary.`
                : config.description;

    return (
        <AppLayout title={heading}>
            <div className="space-y-6">
                <section className="relative flex flex-col gap-4 overflow-hidden rounded-3xl border border-teal-900 bg-gradient-to-br from-teal-950 via-teal-900 to-slate-900 p-6 text-white shadow-sm sm:flex-row sm:items-end sm:justify-between sm:p-8">
                    <div>
                        <Link to="/dashboard" className="mb-4 inline-flex min-h-10 items-center gap-2 text-sm font-medium text-teal-100 transition hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white"><ArrowLeft size={16} /> Dashboard</Link>
                        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-teal-200">Patient health workspace</p>
                        <h2 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">{heading}</h2>
                        <p className="mt-3 max-w-2xl text-sm leading-6 text-teal-50/90 sm:text-base">{subheading}</p>
                    </div>
                    {!recordsMode && <button type="button" onClick={startNew} className="inline-flex min-h-11 shrink-0 items-center justify-center gap-2 rounded-xl bg-white px-4 font-semibold text-teal-900 transition hover:bg-teal-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white focus-visible:ring-offset-2 focus-visible:ring-offset-teal-900"><Plus size={18} /> {addLabel}</button>}
                </section>

                {(mode === "history" || recordsMode) && profile && (
                    <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm md:p-6">
                        <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                            <div className="flex items-start gap-3"><ClipboardPlus className="mt-0.5 shrink-0 text-teal-700" /><div><h3 className="font-semibold text-slate-900">High-level Health Profile summary</h3><p className="mt-1 text-sm leading-5 text-slate-600">These summary fields remain separate from individual dated history entries. Blank means not provided, not a negative finding.</p></div></div>
                            <Link to="/patient/profile" className="inline-flex min-h-10 items-center rounded-lg px-2 text-sm font-semibold text-teal-800 transition hover:bg-teal-50 hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600">Edit Health Profile</Link>
                        </div>
                        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                            {legacyFields.map(([label, key]) => <div key={key} className="rounded-xl border border-slate-200 bg-slate-50 p-4"><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p><p className="mt-2 whitespace-pre-wrap break-words text-sm leading-6 text-slate-800">{profile[key] || "Not provided"}</p></div>)}
                        </div>
                    </section>
                )}

                {recordsMode && profile && (
                    <section className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                        {[["Blood group", profile.bloodGroup], ["Date of birth", asDate(profile.dateOfBirth)], ["Height", profile.heightCm != null ? `${profile.heightCm} cm` : ""], ["Weight", profile.weightKg != null ? `${profile.weightKg} kg` : ""]].map(([label, value]) => <div key={label} className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm"><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</p><p className="mt-2 font-semibold text-slate-900">{value || "Not provided"}</p>{label === "Blood group" && profile.bloodGroupSourceDocumentId && <Link to={`/patient/documents/${profile.bloodGroupSourceDocumentId}/review`} className="mt-2 inline-flex min-h-10 items-center text-xs font-semibold text-teal-800 underline underline-offset-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600">Patient-approved · View source</Link>}</div>)}
                    </section>
                )}

                {(mode === "history" || recordsMode) && (
                    <section className="flex flex-col gap-3 rounded-2xl border border-teal-100 bg-teal-50/70 p-4 sm:flex-row sm:items-center sm:justify-between sm:p-5">
                        <div className="flex items-start gap-3"><ShieldCheck className="mt-0.5 shrink-0 text-teal-800" size={19} /><p className="text-sm leading-6 text-teal-950"><span className="font-semibold">Document suggestions awaiting review</span> are not shown as health records. They remain in Medical Documents until you explicitly approve them.</p></div>
                        <Link to="/patient/documents" className="inline-flex min-h-11 shrink-0 items-center justify-center rounded-lg border border-teal-200 bg-white px-4 text-sm font-semibold text-teal-900 transition hover:bg-teal-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2">Review documents</Link>
                    </section>
                )}

                {formOpen && !recordsMode && (
                    <form onSubmit={handleSubmit} className="rounded-2xl border border-teal-200 bg-white p-5 shadow-sm md:p-6">
                        <div className="mb-5 flex items-start justify-between gap-3"><div><h3 className="text-lg font-semibold text-slate-900">{editing ? `Edit ${entryLabel}` : `Add ${entryLabel}`}</h3><p className="mt-1 text-sm leading-5 text-slate-600">{formDescription}</p></div><button type="button" disabled={saving} onClick={() => setFormOpen(false)} className="inline-flex min-h-11 shrink-0 items-center rounded-lg border border-slate-300 px-3 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 disabled:cursor-not-allowed disabled:opacity-60">Cancel</button></div>
                        <div className="grid gap-x-5 gap-y-4 sm:grid-cols-2">
                            {config.fields.map((field) => <Field key={field.name} field={field} value={form[field.name]} onChange={handleChange} />)}
                        </div>
                        <div className="mt-6 flex justify-end"><button disabled={saving} className="inline-flex min-h-11 items-center justify-center rounded-xl bg-teal-800 px-5 font-semibold text-white transition hover:bg-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-60">{saving ? "Saving…" : editing ? "Save changes" : `Add ${entryLabel}`}</button></div>
                    </form>
                )}

                {loadError && itemsLoaded && <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-950"><p>{loadError}</p><button type="button" onClick={() => { void load(); }} className="inline-flex min-h-11 items-center rounded-lg px-3 font-semibold underline underline-offset-2 transition hover:bg-amber-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-600">Try again</button></div>}
                <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm md:p-6">
                    <div className="mb-4 flex items-center gap-3"><CalendarDays className="text-teal-700" /><div><h3 className="font-semibold text-slate-900">{listTitle}</h3><p className="text-sm text-slate-500">Entries are scoped to your signed-in account.</p></div></div>
                    {loading ? <div aria-live="polite" className="animate-pulse rounded-xl bg-slate-100 p-8 text-center text-sm text-slate-500">Loading your information…</div>
                        : !itemsLoaded ? <div role="alert" className="rounded-xl border border-amber-200 bg-amber-50 p-6 text-center"><p className="font-medium text-amber-950">Information could not be loaded</p><p className="mt-1 text-sm text-amber-900">{loadError || `Unable to load ${config.title.toLowerCase()}.`}</p><button type="button" onClick={() => { void load(); }} className="mt-3 inline-flex min-h-11 items-center justify-center rounded-lg border border-amber-300 bg-white px-4 text-sm font-semibold text-amber-950 transition hover:bg-amber-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-600">Retry</button></div>
                        : items.length === 0 ? <div className="rounded-xl border border-dashed border-slate-300 bg-slate-50 p-8 text-center"><p className="font-medium text-slate-800">{emptyTitle}</p><p className="mt-1 text-sm text-slate-600">{emptyDescription}</p>{!recordsMode && <button type="button" onClick={startNew} className="mt-4 inline-flex min-h-11 items-center justify-center rounded-lg bg-teal-800 px-4 py-2 text-sm font-semibold text-white transition hover:bg-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2">{addLabel}</button>}</div>
                            : <div className="grid gap-4 md:grid-cols-2">
                                {items.map((item) => {
                                    const itemMode = mode === "records" ? "history" : mode;
                                    const name = displayName(itemMode, item);
                                    const sourceLabel = item.source === "PATIENT_ENTERED"
                                        ? "Patient-entered information"
                                        : item.source === "DOCUMENT_APPROVED"
                                            ? item.sourceDocumentId
                                                ? `Document-approved · unchanged (source #${item.sourceDocumentId})`
                                                : "Document-approved · unchanged (original source unavailable)"
                                            : item.source === "DOCUMENT_APPROVED_EDITED"
                                                ? item.sourceDocumentId
                                                    ? `Document-derived · edited by patient (original source #${item.sourceDocumentId})`
                                                    : "Document-derived · edited by patient (original source unavailable)"
                                                : "Source not recorded";

                                    return <article
                                        key={item.id ?? "legacy-contact"}
                                        className={`rounded-2xl border p-4 shadow-sm ${item.primaryContact ? "border-teal-300 bg-teal-50/40 ring-1 ring-teal-100" : "border-slate-200 bg-white"}`}
                                    >
                                        <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                                            <div className="min-w-0">
                                                <div className="flex flex-wrap items-center gap-2">
                                                    <h4 className="break-words text-base font-semibold text-slate-900 sm:text-lg">{name}</h4>
                                                    {(mode === "family" || mode === "contacts") && item.relationship && <span className="rounded-full bg-slate-100 px-2.5 py-1 text-xs font-semibold text-slate-700">{item.relationship}</span>}
                                                    {mode === "contacts" && <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${item.primaryContact ? "bg-teal-100 text-teal-900" : "bg-slate-100 text-slate-700"}`}>{item.primaryContact ? "Primary contact" : "Secondary contact"}</span>}
                                                    {item.legacyProfileContact && <span className="rounded-full bg-amber-50 px-2.5 py-1 text-xs font-semibold text-amber-900">From Health Profile</span>}
                                                    {(mode === "history" || recordsMode) && <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${item.source === "DOCUMENT_APPROVED" || item.source === "DOCUMENT_APPROVED_EDITED" ? "bg-teal-50 text-teal-900" : "bg-slate-100 text-slate-700"}`}>{sourceLabel}</span>}
                                                </div>
                                                {mode === "history" || recordsMode ? <p className="mt-1 break-words text-sm capitalize text-slate-500">{displayType(itemMode, item)}{item.eventDate ? ` · ${asDate(item.eventDate)}` : ""}</p> : null}
                                            </div>
                                            {!recordsMode && <div className="flex shrink-0 flex-wrap gap-2">
                                                <button type="button" onClick={() => startEdit(item)} aria-label={`Edit ${name}`} className="inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-slate-300 bg-white px-3 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 hover:text-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600"><Pencil size={15} /> Edit</button>
                                                <button type="button" disabled={deletingId === (item.id ?? "legacy-contact")} onClick={() => handleDelete(item)} aria-label={`Delete ${name}`} className="inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-rose-200 bg-white px-3 text-sm font-semibold text-rose-800 transition hover:bg-rose-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500 disabled:cursor-wait disabled:opacity-60"><Trash2 size={15} /> {deletingId === (item.id ?? "legacy-contact") ? "Deleting…" : "Delete"}</button>
                                            </div>}
                                        </div>
                                        {mode === "family" ? (
                                            <div className="mt-4 space-y-3">
                                                <dl className="grid gap-3 sm:grid-cols-2">
                                                    {[
                                                        ["Date of birth", asDate(item.dateOfBirth)],
                                                        ["Blood group", item.bloodGroup],
                                                        ["Allergies", item.allergies],
                                                        ["Relevant conditions", item.medicalConditions],
                                                    ].map(([label, value]) => <div key={label} className="min-w-0 rounded-xl border border-slate-200 bg-slate-50 p-3.5"><dt className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</dt><dd className="mt-1.5 whitespace-pre-wrap break-words text-sm leading-5 text-slate-800">{value || "Not provided"}</dd></div>)}
                                                </dl>
                                                {item.notes && <div className="rounded-xl border border-slate-200 bg-white p-3.5"><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Additional notes</p><p className="mt-1.5 whitespace-pre-wrap break-words text-sm leading-5 text-slate-800">{item.notes}</p></div>}
                                            </div>
                                        ) : mode === "contacts" ? (
                                            <div className="mt-4 grid gap-3 sm:grid-cols-2">
                                                <div className={`rounded-xl border p-3.5 ${item.primaryContact ? "border-teal-200 bg-white" : "border-slate-200 bg-slate-50"}`}>
                                                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Phone number</p>
                                                    <p className="mt-1.5 break-all text-lg font-semibold leading-6 tracking-wide text-slate-900">{item.phoneNumber || "Not provided"}</p>
                                                    {callHref(item.phoneNumber) ? <a href={callHref(item.phoneNumber)} className="mt-3 inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-lg bg-teal-800 px-4 text-sm font-semibold text-white transition hover:bg-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 sm:w-auto"><Phone size={16} /> Call contact</a> : <p className="mt-2 text-xs leading-5 text-slate-500">A call link is unavailable for this phone number.</p>}
                                                </div>
                                                <div className="rounded-xl border border-slate-200 bg-slate-50 p-3.5"><p className="text-xs font-semibold uppercase tracking-wide text-slate-500">Email</p><p className="mt-1.5 break-all text-sm leading-6 text-slate-800">{item.email || "Not provided"}</p></div>
                                                {item.legacyProfileContact && <p className="sm:col-span-2 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs leading-5 text-amber-900">Previously saved in Health Profile. Saving edits will add it to your contact list.</p>}
                                            </div>
                                        ) : (
                                            <div className="mt-3 space-y-1 break-words text-sm leading-6 text-slate-700">
                                                {item.description && <p>{item.description}</p>}{item.medicalConditions && <p><strong>Conditions:</strong> {item.medicalConditions}</p>}{item.allergies && <p><strong>Allergies:</strong> {item.allergies}</p>}
                                                {item.severity && <p><strong>Severity:</strong> {item.severity}</p>}{item.dosage && <p><strong>Dosage:</strong> {item.dosage}</p>}{item.frequency && <p><strong>Frequency:</strong> {item.frequency}</p>}
                                                {item.provider && <p><strong>Provider:</strong> {item.provider}</p>}
                                                {item.labValue && <p className="pt-1 text-slate-700">Result: {item.labValue}{item.unit ? ` ${item.unit}` : ""}{item.referenceRange ? ` · Reference range ${item.referenceRange}` : ""}</p>}
                                                {item.sourceDocumentId && <Link to={`/patient/documents/${item.sourceDocumentId}/review`} className="inline-flex min-h-10 items-center text-sm font-semibold text-teal-800 underline underline-offset-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600">View source document</Link>}
                                            </div>
                                        )}
                                    </article>;
                                })}
                            </div>}
                </section>
            </div>
        </AppLayout>
    );
}
