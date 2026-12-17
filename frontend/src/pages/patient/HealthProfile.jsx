import { useEffect, useState } from "react";
import { ArrowLeft, ArrowRight, HeartPulse, Save, ShieldCheck } from "lucide-react";
import { Link } from "react-router-dom";
import { toast } from "react-hot-toast";
import AppLayout from "../../components/layout/AppLayout";
import { useAuth } from "../../context/AuthContext";
import patientService from "../../services/patientService";

const blankProfile = (user) => ({
    fullName: user?.fullName || "", phoneNumber: user?.phoneNumber || "",
    dateOfBirth: "", gender: "", bloodGroup: "", heightCm: "", weightKg: "",
    allergies: "", chronicDiseases: "", currentMedications: "", previousSurgeries: "",
    emergencyContactName: "", emergencyContactPhone: "", emergencyContactRelation: "", medicalNotes: "",
});

const profileFields = [
    { name: "fullName", label: "Full name", required: true, span: true },
    { name: "phoneNumber", label: "Phone number", type: "tel", required: true, pattern: "[0-9+() -]{7,20}" },
    { name: "dateOfBirth", label: "Date of birth", type: "date" },
    { name: "gender", label: "Gender", type: "select", options: [["", "Choose if you wish"], ["Female", "Female"], ["Male", "Male"], ["Non-binary", "Non-binary"], ["Other", "Other"], ["Prefer not to say", "Prefer not to say"]] },
    { name: "bloodGroup", label: "Blood group", type: "select", options: [["", "Not recorded"], ["A+", "A+"], ["A-", "A-"], ["B+", "B+"], ["B-", "B-"], ["AB+", "AB+"], ["AB-", "AB-"], ["O+", "O+"], ["O-", "O-"], ["Unknown", "Unknown"]] },
    { name: "heightCm", label: "Height (cm)", type: "number", min: 20, max: 300 },
    { name: "weightKg", label: "Weight (kg)", type: "number", min: 1, max: 700, step: "0.1" },
];

const healthFields = [
    ["allergies", "Allergies", "List any known allergies. Use ‘None known’ only if you are sure."],
    ["chronicDiseases", "Chronic conditions", "Patient-entered conditions; this is not a diagnosis."],
    ["currentMedications", "Current medications", "Medication names and details as you know them."],
    ["previousSurgeries", "Surgeries and procedures", "Previous procedures and dates, if known."],
    ["medicalNotes", "Additional notes", "Other information you want available in an emergency."],
];

function TextInput({ field, value, onChange }) {
    const style = "mt-1 min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm outline-none transition focus-visible:border-teal-700 focus-visible:ring-2 focus-visible:ring-teal-100";
    return <div className={field.span ? "sm:col-span-2" : ""}>
        <label htmlFor={field.name} className="text-sm font-medium text-slate-700">{field.label}</label>
        {field.type === "select" ? <select id={field.name} name={field.name} required={field.required} value={value ?? ""} onChange={onChange} className={style}>{field.options.map(([option, label]) => <option key={option} value={option}>{label}</option>)}</select>
            : <input id={field.name} name={field.name} type={field.type || "text"} required={field.required} pattern={field.pattern} min={field.min} max={field.max} step={field.step} value={value ?? ""} onChange={onChange} className={style} />}
    </div>;
}

export default function HealthProfile() {
    const { user, updateUser } = useAuth();
    const [form, setForm] = useState(() => blankProfile(user));
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [loadError, setLoadError] = useState("");

    useEffect(() => {
        let active = true;
        patientService.getProfile().then((profile) => {
            if (active) setForm({ ...blankProfile(user), ...profile,
                dateOfBirth: profile.dateOfBirth || "", heightCm: profile.heightCm ?? "", weightKg: profile.weightKg ?? "",
            });
        }).catch((error) => {
            if (error?.response?.status !== 404) {
                if (active) setLoadError(error?.response?.data?.message || "Could not load your profile. You can retry below.");
            }
        }).finally(() => { if (active) setLoading(false); });
        return () => { active = false; };
    }, [user]);

    const handleChange = (event) => setForm((current) => ({ ...current, [event.target.name]: event.target.value }));

    const handleSubmit = async (event) => {
        event.preventDefault();
        if (!form.fullName.trim() || !form.phoneNumber.trim()) {
            toast.error("Name and phone number are required.");
            return;
        }
        setSaving(true);
        try {
            const payload = { ...form,
                heightCm: form.heightCm === "" ? null : Number(form.heightCm),
                weightKg: form.weightKg === "" ? null : Number(form.weightKg),
                dateOfBirth: form.dateOfBirth || null,
            };
            const saved = await patientService.createOrUpdateProfile(payload);
            setForm((current) => ({ ...current, ...saved,
                dateOfBirth: saved.dateOfBirth || "", heightCm: saved.heightCm ?? "", weightKg: saved.weightKg ?? "",
            }));
            updateUser({ fullName: saved.fullName, phoneNumber: saved.phoneNumber });
            toast.success("Your health profile was saved.");
        } catch (error) {
            toast.error(error?.response?.data?.message || "Unable to save your profile. Check your details and try again.");
        } finally { setSaving(false); }
    };

    const reload = () => {
        setLoading(true);
        setLoadError("");
        patientService.getProfile().then((profile) => setForm({ ...blankProfile(user), ...profile,
            dateOfBirth: profile.dateOfBirth || "", heightCm: profile.heightCm ?? "", weightKg: profile.weightKg ?? "",
        })).catch((error) => setLoadError(error?.response?.data?.message || "Could not load your profile."))
            .finally(() => setLoading(false));
    };

    return <AppLayout title="Personal health profile">
        <div className="space-y-6">
            <section className="relative overflow-hidden rounded-3xl border border-teal-900 bg-gradient-to-br from-teal-950 via-teal-900 to-slate-900 p-6 text-white shadow-sm sm:p-8">
                <div className="relative flex items-start gap-4">
                    <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border border-white/15 bg-white/10 text-teal-100"><HeartPulse size={22} /></div>
                    <div>
                        <Link to="/dashboard" className="mb-4 inline-flex min-h-10 items-center gap-2 text-sm font-medium text-teal-100 transition hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white"><ArrowLeft size={16} /> Dashboard</Link>
                        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-teal-200">Your information</p>
                        <h2 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">Personal health profile</h2>
                        <p className="mt-3 max-w-2xl text-sm leading-6 text-teal-50/90 sm:text-base">Keep your details current. Blank fields mean information was not provided; they are not negative medical findings.</p>
                    </div>
                </div>
            </section>

            {loadError && <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-950"><p>{loadError}</p><button type="button" onClick={reload} className="inline-flex min-h-10 items-center rounded-lg px-3 font-semibold text-amber-950 underline underline-offset-2 transition hover:bg-amber-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-amber-600">Retry</button></div>}
            {loading ? <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-600 shadow-sm" aria-live="polite">Loading your profile…</div> : <form onSubmit={handleSubmit} className="space-y-6">
                <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm md:p-6">
                    <div className="mb-5"><h3 className="text-lg font-semibold text-slate-900">Personal details</h3><p className="mt-1 text-sm text-slate-500">Your name and phone are linked to your account.</p></div>
                    <div className="grid gap-4 sm:grid-cols-2">{profileFields.map((field) => <TextInput key={field.name} field={field} value={form[field.name]} onChange={handleChange} />)}</div>
                    {form.bloodGroupSourceDocumentId && <div className="mt-4 flex flex-wrap items-center gap-2"><span className="inline-flex min-h-8 items-center gap-1.5 rounded-full bg-teal-50 px-3 py-1 text-xs font-semibold text-teal-900"><ShieldCheck size={14} /> Patient-approved from document</span><Link className="inline-flex min-h-10 items-center rounded-lg px-2 text-sm font-semibold text-teal-800 underline underline-offset-2 transition hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600" to={`/patient/documents/${form.bloodGroupSourceDocumentId}/review`}>View source document</Link></div>}
                </section>

                <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm md:p-6">
                    <div className="mb-5"><h3 className="text-lg font-semibold text-slate-900">Emergency health summary</h3><p className="mt-1 text-sm leading-5 text-slate-600">High-level information for your passport. Leave unknown details blank; enter “None known” for allergies only when you have confirmed it. Separately dated history entries remain in Medical History.</p></div>
                    <div className="grid gap-5 sm:grid-cols-2">{healthFields.map(([name, label, hint]) => <div key={name} className={name === "medicalNotes" ? "sm:col-span-2" : ""}><label htmlFor={name} className="text-sm font-medium text-slate-700">{label}</label><p className="mt-1 text-xs text-slate-500">{hint}</p><textarea id={name} name={name} rows="3" value={form[name] || ""} onChange={handleChange} className="mt-2 min-h-24 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm outline-none transition focus-visible:border-teal-700 focus-visible:ring-2 focus-visible:ring-teal-100" /></div>)}</div>
                </section>

                <section className="rounded-2xl border border-teal-100 bg-teal-50/70 p-5 md:flex md:items-center md:justify-between md:p-6"><div><h3 className="font-semibold text-teal-950">Emergency contacts</h3><p className="mt-1 text-sm leading-5 text-teal-900">Manage contacts and choose the primary contact shown on your emergency passport.</p></div><Link to="/patient/emergency-contacts" className="mt-4 inline-flex min-h-11 items-center gap-2 rounded-xl border border-teal-200 bg-white px-4 text-sm font-semibold text-teal-900 transition hover:bg-teal-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 md:mt-0">Manage contacts <ArrowRight size={16} /></Link></section>

                <div className="flex justify-end"><button disabled={saving} className="inline-flex min-h-12 items-center gap-2 rounded-xl bg-teal-800 px-5 font-semibold text-white transition hover:bg-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-60"><Save size={18} />{saving ? "Saving…" : "Save profile"}</button></div>
            </form>}
        </div>
    </AppLayout>;
}
