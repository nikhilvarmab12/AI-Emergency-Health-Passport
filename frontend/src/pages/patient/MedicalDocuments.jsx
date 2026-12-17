import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { AlertTriangle, ArrowLeft, Download, FileText, LoaderCircle, RefreshCw, Search, ShieldCheck, Trash2, Upload, X } from "lucide-react";
import { toast } from "react-hot-toast";
import AppLayout from "../../components/layout/AppLayout";
import documentService from "../../services/documentService";

const categories = [
    ["LAB_REPORT", "Blood or lab report"],
    ["PRESCRIPTION", "Prescription"],
    ["DISCHARGE_SUMMARY", "Discharge summary"],
    ["DIAGNOSTIC_REPORT", "Diagnostic report"],
    ["IMAGING", "Scan or imaging report"],
    ["OTHER", "Other medical document"],
];

const documentStatuses = [
    ["UPLOADED", "Uploaded"],
    ["PROCESSING", "Processing"],
    ["EXTRACTED", "Extracted"],
    ["REVIEW_REQUIRED", "Needs review"],
    ["APPROVED", "Approved"],
    ["FAILED", "Failed"],
];

const labelFor = (value) => value?.toLowerCase().replaceAll("_", " ").replace(/\b\w/g, (letter) => letter.toUpperCase()) || "Unknown";
const statusTone = (status) => {
    if (status === "FAILED") return "bg-rose-50 text-rose-800 ring-1 ring-inset ring-rose-200";
    if (["APPROVED", "EXTRACTED"].includes(status)) return "bg-emerald-50 text-emerald-800 ring-1 ring-inset ring-emerald-200";
    if (status === "REJECTED") return "bg-slate-100 text-slate-700 ring-1 ring-inset ring-slate-200";
    return "bg-amber-50 text-amber-900 ring-1 ring-inset ring-amber-200";
};
const safeMessage = (error, fallback) => error?.response?.data?.message || fallback;
const supportedExtractionCategories = new Set([
    "BLOOD_GROUP",
    "ALLERGY",
    "MEDICATION",
    "CONDITION",
    "SURGERY",
    "LAB_RESULT",
]);
const reviewOnlyAllergyLabels = new Set([
    "ALLERGY_NEGATIVE_REQUIRES_REVIEW",
    "ALLERGY_SUBSTANCE_SPECIFIC_NEGATIVE_REQUIRES_REVIEW",
    "ALLERGY_UNKNOWN_REQUIRES_REVIEW",
    "ALLERGY_UNCERTAIN_REQUIRES_REVIEW",
]);
const isPendingReviewItem = (item) => ["PENDING", "NEEDS_REVIEW"].includes(item.status);
const isExplicitNegativeItem = (item) =>
    item.confidenceLabel === "EXPLICIT_NEGATIVE_REQUIRES_REVIEW";
const isReviewOnlyAllergyItem = (item) =>
    item.category === "ALLERGY" && reviewOnlyAllergyLabels.has(item.confidenceLabel);
const canApproveExtraction = (item) =>
    isPendingReviewItem(item)
    && supportedExtractionCategories.has(item.category)
    && !isExplicitNegativeItem(item)
    && !isReviewOnlyAllergyItem(item);

function StatusBadge({ status }) {
    return <span className={`inline-flex items-center rounded-full px-2.5 py-1 text-xs font-semibold ${statusTone(status)}`}>{labelFor(status)}</span>;
}

function UploadCard({ onUploaded }) {
    const inputRef = useRef(null);
    const [file, setFile] = useState(null);
    const [category, setCategory] = useState("LAB_REPORT");
    const [description, setDescription] = useState("");
    const [progress, setProgress] = useState(0);
    const [uploading, setUploading] = useState(false);
    const [dragging, setDragging] = useState(false);

    const pickFile = (selected) => {
        if (!selected) return;
        const extension = selected.name.split(".").pop()?.toLowerCase();
        const mimeByExtension = {
            pdf: ["application/pdf"],
            jpg: ["image/jpeg"],
            jpeg: ["image/jpeg"],
            png: ["image/png"],
        };
        const acceptedMimeTypes = mimeByExtension[extension];
        const declaredType = selected.type?.toLowerCase();
        if (selected.size > 10 * 1024 * 1024) {
            setFile(null);
            if (inputRef.current) inputRef.current.value = "";
            toast.error("Choose a document no larger than 10 MB.");
            return;
        }
        if (!acceptedMimeTypes
            || (declaredType && declaredType !== "application/octet-stream"
                && !acceptedMimeTypes.includes(declaredType))) {
            setFile(null);
            if (inputRef.current) inputRef.current.value = "";
            toast.error("Choose a PDF, JPG, JPEG, or PNG file.");
            return;
        }
        setFile(selected);
    };

    const upload = async (event) => {
        event.preventDefault();
        if (!file) return;
        setUploading(true);
        setProgress(0);
        try {
            const created = await documentService.upload(file, category, description, (eventProgress) => {
                if (eventProgress.total) setProgress(Math.round((eventProgress.loaded * 100) / eventProgress.total));
            });
            toast.success("Document uploaded securely.");
            setFile(null);
            setDescription("");
            if (inputRef.current) inputRef.current.value = "";
            await onUploaded(created);
        } catch (error) {
            toast.error(safeMessage(error, "The document could not be uploaded."));
        } finally {
            setUploading(false);
        }
    };

    return (
        <form onSubmit={upload} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
            <div className="flex items-start gap-3">
                <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-teal-50 text-teal-800"><Upload size={20} /></span>
                <div>
                    <p className="text-xs font-semibold uppercase tracking-wide text-teal-800">Private health records</p>
                    <h2 className="mt-1 text-lg font-semibold tracking-tight text-slate-900">Upload a medical document</h2>
                    <p className="mt-1 text-sm leading-5 text-slate-600">PDF, JPG, JPEG, or PNG · up to 10 MB · private to your account</p>
                </div>
            </div>
            <div
                onDragOver={(event) => { event.preventDefault(); setDragging(true); }}
                onDragLeave={() => setDragging(false)}
                onDrop={(event) => { event.preventDefault(); setDragging(false); pickFile(event.dataTransfer.files?.[0]); }}
                className={`mt-5 rounded-xl border-2 border-dashed p-5 text-center transition-colors sm:p-7 ${dragging ? "border-teal-600 bg-teal-50" : "border-slate-300 bg-slate-50 hover:border-slate-400"}`}
            >
                <FileText className="mx-auto text-slate-500" size={28} aria-hidden="true" />
                <p className="mt-3 break-all text-sm font-medium text-slate-800">{file?.name || "Drag a file here or browse your device"}</p>
                {file && <p className="mt-1 text-xs text-slate-500">{(file.size / (1024 * 1024)).toFixed(2)} MB selected</p>}
                <input ref={inputRef} type="file" accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png" className="sr-only" onChange={(event) => pickFile(event.target.files?.[0])} />
                <button type="button" onClick={() => inputRef.current?.click()} className="mt-4 inline-flex min-h-11 items-center justify-center rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2">Browse files</button>
            </div>
            <div className="mt-4 grid gap-4 sm:grid-cols-2">
                <label className="text-sm font-medium text-slate-700">Document category
                    <select value={category} onChange={(event) => setCategory(event.target.value)} className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-slate-900 outline-none transition focus:border-teal-700 focus:ring-2 focus:ring-teal-100">
                        {categories.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                    </select>
                </label>
                <label className="text-sm font-medium text-slate-700">Description (optional)
                    <input maxLength="500" value={description} onChange={(event) => setDescription(event.target.value)} className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 px-3 py-2.5 text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-teal-700 focus:ring-2 focus:ring-teal-100" placeholder="For example, annual blood work" />
                </label>
            </div>
            {uploading && <div className="mt-4 rounded-xl bg-slate-50 p-3" aria-live="polite"><div className="flex justify-between text-xs font-medium text-slate-600"><span>Uploading securely</span><span>{progress}%</span></div><progress className="mt-2 h-2 w-full overflow-hidden rounded-full accent-teal-700" max="100" value={progress} /></div>}
            <button disabled={!file || uploading} className="mt-5 inline-flex min-h-11 items-center justify-center gap-2 rounded-xl bg-teal-800 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50">
                {uploading ? <LoaderCircle className="animate-spin" size={17} /> : <Upload size={17} />} {uploading ? "Uploading document" : "Upload document"}
            </button>
        </form>
    );
}

function DocumentList({ documents, onOpen, onDelete, onExtract, extractingId, hasActiveFilters, onClearFilters }) {
    if (!documents.length) return <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center shadow-sm">
        <FileText className="mx-auto text-slate-400" size={30} />
        <h2 className="mt-3 font-semibold text-slate-900">{hasActiveFilters ? "No documents match your search" : "No documents uploaded"}</h2>
        <p className="mt-1 text-sm text-slate-600">{hasActiveFilters ? "Try a different search or clear the selected filters to see your documents." : "Uploaded files will appear here. Nothing is extracted or saved without your review."}</p>
        {hasActiveFilters && <button type="button" onClick={onClearFilters} className="mt-4 inline-flex min-h-11 items-center justify-center rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2">Clear search and filters</button>}
    </div>;
    return <div className="space-y-3">{documents.map((document) => <article key={document.id} className={`rounded-2xl border p-4 shadow-sm transition hover:shadow-md sm:p-5 ${document.status === "REVIEW_REQUIRED" ? "border-amber-300 bg-amber-50/30 hover:border-amber-400" : "border-slate-200 bg-white hover:border-slate-300"}`}>
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <button type="button" onClick={() => onOpen(document.id)} className="flex min-w-0 items-start gap-3 rounded-lg text-left focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 sm:flex-1">
                <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-teal-50 text-teal-800"><FileText size={19} /></span>
                <span className="min-w-0 flex-1">
                    <span className="block truncate font-semibold text-slate-900">{document.originalFilename}</span>
                    <span className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-slate-500"><span>{labelFor(document.category)}</span><span aria-hidden="true">·</span><span>{(document.sizeBytes / (1024 * 1024)).toFixed(2)} MB</span><span aria-hidden="true">·</span><span>{new Date(document.createdAt).toLocaleDateString()}</span></span>
                    {document.description && <span className="mt-2 block truncate text-sm text-slate-600">{document.description}</span>}
                </span>
            </button>
            <div className="flex flex-wrap items-center gap-2 border-t border-slate-100 pt-3 sm:justify-end sm:border-0 sm:pt-0">
                <StatusBadge status={document.status} />
                {document.status === "REVIEW_REQUIRED" && <span className="inline-flex min-h-7 items-center gap-1 rounded-full bg-amber-100 px-2.5 py-1 text-xs font-semibold text-amber-900"><AlertTriangle size={13} /> Needs your review</span>}
                {document.status === "UPLOADED" || document.status === "FAILED" ? <button type="button" disabled={extractingId === document.id} onClick={() => onExtract(document.id)} className="inline-flex min-h-10 items-center justify-center rounded-lg border border-teal-200 px-3 py-2 text-xs font-semibold text-teal-900 transition hover:bg-teal-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-60">{extractingId === document.id ? <span className="inline-flex items-center gap-1"><LoaderCircle className="animate-spin" size={14} /> Processing</span> : document.status === "FAILED" ? "Retry extraction" : "Extract text"}</button> : null}
                <button type="button" aria-label={`Review ${document.originalFilename}`} onClick={() => onOpen(document.id)} className="inline-flex min-h-10 items-center justify-center rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2">Review</button>
                <button type="button" aria-label={`Delete ${document.originalFilename}`} onClick={() => onDelete(document)} className="inline-flex h-10 w-10 items-center justify-center rounded-lg text-slate-500 transition hover:bg-rose-50 hover:text-rose-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:ring-offset-2"><Trash2 size={16} /></button>
            </div>
        </div>
    </article>)}</div>;
}

function ExtractionReview({ document, onRefresh }) {
    const [items, setItems] = useState([]);
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState("");
    const [editingId, setEditingId] = useState(null);
    const [edit, setEdit] = useState({});
    const [selected, setSelected] = useState([]);
    const [saving, setSaving] = useState(false);
    const [previewUrl, setPreviewUrl] = useState("");

    const syncReviewItems = useCallback((result) => {
        const nextItems = Array.isArray(result) ? result : [];
        setItems(nextItems);
        setSelected((current) => current.filter((id) =>
            nextItems.some((item) => item.id === id && canApproveExtraction(item))));
        setEditingId((current) => {
            const editingItem = nextItems.find((item) => item.id === current);
            return editingItem && canApproveExtraction(editingItem) ? current : null;
        });
    }, []);

    const loadItems = useCallback(async (showLoading = false) => {
        if (showLoading) {
            setLoading(true);
            setLoadError("");
        }
        try {
            const result = await documentService.extractions(document.id);
            syncReviewItems(result);
            setLoadError("");
        } catch (error) {
            const message = safeMessage(error, "Extracted information could not be loaded.");
            setLoadError(message);
            toast.error(message);
        }
        finally { setLoading(false); }
    }, [document.id, syncReviewItems]);

    useEffect(() => {
        let active = true;
        const fetchItems = async () => {
            try {
                const result = await documentService.extractions(document.id);
                if (!active) return;
                syncReviewItems(result);
                setLoadError("");
            } catch (error) {
                if (!active) return;
                const message = safeMessage(error, "Extracted information could not be loaded.");
                setLoadError(message);
                toast.error(message);
            } finally {
                if (active) setLoading(false);
            }
        };
        void fetchItems();
        return () => { active = false; };
    }, [document.id, syncReviewItems]);
    useEffect(() => () => { if (previewUrl) URL.revokeObjectURL(previewUrl); }, [previewUrl]);

    const preview = async () => {
        try {
            const file = await documentService.download(document.id);
            const url = URL.createObjectURL(file);
            setPreviewUrl((previous) => { if (previous) URL.revokeObjectURL(previous); return url; });
        } catch (error) { toast.error(safeMessage(error, "The document preview could not be loaded.")); }
    };

    const runExtraction = async () => {
        setSaving(true);
        try { await documentService.extract(document.id); await onRefresh(); await loadItems(true); }
        catch (error) { toast.error(safeMessage(error, "Document extraction could not start.")); }
        finally { setSaving(false); }
    };

    const saveEdit = async (item) => {
        if (!canApproveExtraction(item) || loading || loadError || saving) {
            setEditingId(null);
            toast.error("This item is no longer eligible for editing.");
            return;
        }
        setSaving(true);
        try {
            await documentService.updateExtraction(document.id, item.id, edit);
            setEditingId(null);
            await loadItems(true);
            toast.success("Review edit saved. It still needs your approval.");
        } catch (error) { toast.error(safeMessage(error, "The review edit could not be saved.")); }
        finally { setSaving(false); }
    };

    const approve = async (ids) => {
        const validIds = ids.filter((id, index) =>
            ids.indexOf(id) === index
            && items.some((item) => item.id === id && canApproveExtraction(item)));
        if (loading || loadError || saving || !ids.length || validIds.length !== ids.length) {
            setSelected((current) => current.filter((id) =>
                items.some((item) => item.id === id && canApproveExtraction(item))));
            if (ids.length && validIds.length !== ids.length) {
                toast.error("The review list changed. Refresh it and select only eligible items.");
            }
            return;
        }
        if (!window.confirm(`Save ${validIds.length} selected item(s) to your health record? This is your explicit approval. Existing profile information will only be changed for a selected, approved blood group.`)) return;
        setSaving(true);
        try {
            await documentService.approve(document.id, validIds);
            setSelected([]);
            await Promise.all([loadItems(true), onRefresh()]);
            toast.success("Selected information was reviewed and saved where supported.");
        } catch (error) { toast.error(safeMessage(error, "Selected information could not be approved.")); }
        finally { setSaving(false); }
    };

    const reject = async (ids) => {
        const validIds = ids.filter((id, index) =>
            ids.indexOf(id) === index
            && items.some((item) => item.id === id && isPendingReviewItem(item)));
        if (loading || loadError || saving || !ids.length || validIds.length !== ids.length) {
            setSelected((current) => current.filter((id) =>
                items.some((item) => item.id === id && canApproveExtraction(item))));
            if (ids.length && validIds.length !== ids.length) {
                toast.error("The review list changed. Refresh it before rejecting these items.");
            }
            return;
        }
        if (!window.confirm(`Reject ${validIds.length} selected suggestion(s)? Rejected suggestions will not be saved to your health record.`)) return;
        setSaving(true);
        try { await documentService.reject(document.id, validIds); setSelected([]); await Promise.all([loadItems(true), onRefresh()]); }
        catch (error) { toast.error(safeMessage(error, "The selected suggestions could not be rejected.")); }
        finally { setSaving(false); }
    };

    const toggleSelected = (id) => {
        const item = items.find((reviewItem) => reviewItem.id === id);
        if (loading || loadError || saving || !item || !canApproveExtraction(item)) return;
        setSelected((current) => current.includes(id)
            ? current.filter((itemId) => itemId !== id)
            : [...current, id]);
    };
    const selectablePending = items.filter(canApproveExtraction);
    const previewIsImage = document.contentType?.startsWith("image/");

    return <div className="space-y-5">
        <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:flex sm:items-center sm:justify-between sm:gap-5 sm:p-5">
            <div className="flex min-w-0 items-start gap-3">
                <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-teal-50 text-teal-800"><FileText size={20} /></span>
                <div className="min-w-0">
                    <p className="break-all font-semibold text-slate-900">{document.originalFilename}</p>
                    <p className="mt-1 text-sm text-slate-600">{labelFor(document.category)} <span className="mx-1 text-slate-300">·</span> {document.sizeBytes.toLocaleString()} bytes</p>
                    <p className="mt-2 text-xs leading-5 text-slate-500">Extraction mode: local explicit-label matching. AI provider: {document.aiProviderAvailable ? "available" : "not configured"}.</p>
                </div>
            </div>
            <div className="mt-4 flex flex-wrap gap-2 sm:mt-0 sm:shrink-0">
                <button type="button" onClick={preview} className="inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2"><Download size={16} /> Open document</button>
                {["UPLOADED", "FAILED"].includes(document.status) && <button type="button" disabled={saving} onClick={runExtraction} className="inline-flex min-h-11 items-center justify-center gap-2 rounded-lg bg-teal-800 px-3 py-2 text-sm font-semibold text-white transition hover:bg-teal-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-50"><RefreshCw size={16} className={saving ? "animate-spin" : ""} /> {saving ? "Processing" : "Extract text"}</button>}
            </div>
        </section>
        {!document.aiProviderAvailable && <div className="flex items-start gap-3 rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm leading-5 text-blue-950"><ShieldCheck size={18} className="mt-0.5 shrink-0" /><p>External AI is not configured. No document is sent to an AI provider. Local matching only suggests values that follow explicit labels in the document.</p></div>}
        {document.processingMessage && <div role="status" className={`flex items-start gap-3 rounded-xl border p-4 text-sm leading-5 ${document.status === "FAILED" ? "border-rose-200 bg-rose-50 text-rose-900" : "border-amber-200 bg-amber-50 text-amber-950"}`}>{document.status === "FAILED" && <AlertTriangle size={18} className="mt-0.5 shrink-0" />}<p>{document.processingMessage}</p></div>}
        {previewUrl && <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm"><div className="flex items-center justify-between border-b border-slate-200 bg-slate-50 px-4 py-3"><p className="text-sm font-semibold text-slate-800">Private document preview</p><button type="button" onClick={() => { URL.revokeObjectURL(previewUrl); setPreviewUrl(""); }} aria-label="Close document preview" className="inline-flex h-9 w-9 items-center justify-center rounded-lg text-slate-500 transition hover:bg-slate-200 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600"><X size={18} /></button></div>{previewIsImage ? <img src={previewUrl} alt="Uploaded medical document" className="mx-auto max-h-[70vh] max-w-full object-contain" /> : <iframe title="Uploaded medical PDF" src={previewUrl} className="h-[70vh] w-full" />}</div>}
        <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
            <div className="flex flex-col gap-3 border-b border-slate-100 pb-4 sm:flex-row sm:items-start sm:justify-between">
                <div><p className="text-xs font-semibold uppercase tracking-wide text-teal-800">Review before saving</p><h2 className="mt-1 text-lg font-semibold tracking-tight text-slate-900">Extracted information</h2><p className="mt-1 max-w-2xl text-sm leading-5 text-slate-600">Suggestions are not confirmed diagnoses. Nothing is saved until you explicitly approve it.</p></div>
                <StatusBadge status={document.status} />
            </div>
            {loading ? <div className="mt-5 flex items-center gap-2 rounded-xl bg-slate-50 p-4 text-sm text-slate-600"><LoaderCircle className="animate-spin text-teal-700" size={17} /> Loading review items…</div> : loadError ? <div role="alert" className="mt-5 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900"><p>{loadError}</p><button type="button" onClick={() => loadItems(true)} className="mt-2 min-h-10 font-semibold underline underline-offset-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500">Try again</button></div> : items.length === 0 ? <div className="mt-5 rounded-xl border border-dashed border-slate-300 bg-slate-50 p-5 text-sm text-slate-700"><p className="font-medium">No review items are available yet.</p><p className="mt-1 leading-5">Text-based PDFs can be processed locally. Image OCR is optional and disabled unless a local Tesseract installation is configured.</p><Link to="/patient/medical-history" className="mt-3 inline-flex min-h-10 items-center font-semibold text-teal-800 hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600">Enter a health record manually</Link></div> : <div className="mt-5 space-y-4">{items.map((item) => {
                const isPending = isPendingReviewItem(item);
                const isExplicitNegative = isExplicitNegativeItem(item);
                const isReviewOnlyAllergy = isReviewOnlyAllergyItem(item);
                const isSupportedCategory = supportedExtractionCategories.has(item.category);
                const canEdit = canApproveExtraction(item);
                const canApprove = canApproveExtraction(item);
                const canBulkSelect = canApprove;
                const isEditing = editingId === item.id && canEdit;

                return <article key={item.id} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm transition hover:border-slate-300 sm:p-5">
                    <div className="flex items-start gap-3">
                        <input aria-label={`Select ${labelFor(item.category)} for approval`} type="checkbox" disabled={!canBulkSelect || loading || Boolean(loadError) || saving} checked={selected.includes(item.id)} onChange={() => toggleSelected(item.id)} className="mt-1 h-5 w-5 shrink-0 rounded border-slate-300 accent-teal-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-40" />
                        <div className="min-w-0 flex-1">
                            <div className="flex flex-wrap items-center gap-2">
                                <span className="inline-flex rounded-md bg-teal-50 px-2.5 py-1 text-xs font-bold uppercase tracking-wide text-teal-900">{labelFor(item.category)}</span>
                                <StatusBadge status={item.status} />
                                <span className="text-xs font-medium text-slate-600">{labelFor(item.confidenceLabel)}</span>
                                {isPending && canApprove && <span className="rounded-full bg-emerald-50 px-2.5 py-1 text-xs font-semibold text-emerald-800">Eligible for approval</span>}
                                {item.sourcePage && <span className="rounded-md bg-slate-100 px-2 py-1 text-xs text-slate-600">Page {item.sourcePage}</span>}
                            </div>
                            {isEditing ? <div className="mt-4 grid gap-3 sm:grid-cols-2">
                                <label className="text-xs font-semibold text-slate-700">Extracted value<input value={edit.extractedValue ?? ""} onChange={(event) => setEdit({ ...edit, extractedValue: event.target.value })} maxLength="5000" className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-900 outline-none focus:border-teal-700 focus:ring-2 focus:ring-teal-100" /></label>
                                {item.category === "MEDICATION" && <><label className="text-xs font-semibold text-slate-700">Dosage<input value={edit.dosage ?? ""} onChange={(event) => setEdit({ ...edit, dosage: event.target.value })} maxLength="120" className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-900 outline-none focus:border-teal-700 focus:ring-2 focus:ring-teal-100" /></label><label className="text-xs font-semibold text-slate-700">Frequency<input value={edit.frequency ?? ""} onChange={(event) => setEdit({ ...edit, frequency: event.target.value })} maxLength="120" className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-900 outline-none focus:border-teal-700 focus:ring-2 focus:ring-teal-100" /></label></>}
                                {item.category === "LAB_RESULT" && <><label className="text-xs font-semibold text-slate-700">Value<input value={edit.labValue ?? ""} onChange={(event) => setEdit({ ...edit, labValue: event.target.value })} maxLength="120" className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-900 outline-none focus:border-teal-700 focus:ring-2 focus:ring-teal-100" /></label><label className="text-xs font-semibold text-slate-700">Unit<input value={edit.unit ?? ""} onChange={(event) => setEdit({ ...edit, unit: event.target.value })} maxLength="40" className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-900 outline-none focus:border-teal-700 focus:ring-2 focus:ring-teal-100" /></label><label className="text-xs font-semibold text-slate-700">Reference range<input value={edit.referenceRange ?? ""} onChange={(event) => setEdit({ ...edit, referenceRange: event.target.value })} maxLength="120" className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-normal text-slate-900 outline-none focus:border-teal-700 focus:ring-2 focus:ring-teal-100" /></label></>}
                                <div className="flex flex-wrap items-end gap-2"><button type="button" disabled={saving} onClick={() => saveEdit(item)} className="min-h-11 rounded-lg bg-slate-800 px-4 py-2 text-sm font-semibold text-white transition hover:bg-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-50">{saving ? "Saving…" : "Save edit"}</button><button type="button" onClick={() => setEditingId(null)} className="min-h-11 rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2">Cancel</button></div>
                            </div> : <div className="mt-4 rounded-xl border border-slate-100 bg-slate-50/80 p-4">
                                <p className="text-[11px] font-semibold uppercase tracking-wide text-slate-500">Suggested information</p>
                                <p className="mt-1 whitespace-pre-wrap break-words text-base font-semibold leading-6 text-slate-900 sm:text-lg">{item.extractedValue}{item.labValue ? ` — ${item.labValue}${item.unit ? ` ${item.unit}` : ""}` : ""}{item.referenceRange ? ` (reference: ${item.referenceRange})` : ""}{item.dosage ? ` · ${item.dosage}` : ""}{item.frequency ? ` · ${item.frequency}` : ""}</p>
                            </div>}
                            {item.warning && <p className="mt-3 flex items-start gap-2 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm leading-5 text-amber-950"><AlertTriangle size={17} className="mt-0.5 shrink-0 text-amber-700" />{item.warning}</p>}
                            {isExplicitNegative
                                ? <p className="mt-3 rounded-xl border border-slate-200 bg-slate-50 p-3 text-sm leading-5 text-slate-700">Explicit negative statement: this is contextual information, not a confirmed surgery record. It cannot be edited or approved into your health history. You may reject it or leave it unapproved here for reference.</p>
                                : isReviewOnlyAllergy
                                    ? <p className="mt-3 rounded-xl border border-slate-200 bg-slate-50 p-3 text-sm leading-5 text-slate-700">{item.confidenceLabel === "ALLERGY_SUBSTANCE_SPECIFIC_NEGATIVE_REQUIRES_REVIEW"
                                    ? "This document says there is no known allergy to a specific substance. That does not establish that there are no other allergies. This statement is contextual and cannot be edited or approved as a positive allergy. You may reject it or leave it unapproved here for reference."
                                    : item.confidenceLabel === "ALLERGY_NEGATIVE_REQUIRES_REVIEW"
                                    ? "This document explicitly states no known allergies. It is not a positive allergy and cannot be edited or approved into your health history. You may reject it or leave it unapproved here for reference."
                                    : item.confidenceLabel === "ALLERGY_UNCERTAIN_REQUIRES_REVIEW"
                                        ? "This document describes an uncertain or unconfirmed allergy statement. It cannot be edited or approved as a positive allergy. You may reject it or leave it unapproved here for reference."
                                        : "This document marks allergy information as unknown or not documented. It neither confirms nor rules out an allergy and cannot be edited or approved into your health history. You may reject it or leave it unapproved here for reference."}</p>
                                : isPending && !isSupportedCategory && <p className="mt-3 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm leading-5 text-amber-950">This category is shown for context but does not map to a structured health record field. It cannot be edited or approved. You may reject it or leave it unapproved here for reference; it will not be added to your Health History.</p>}
                            {item.sourceText && <details className="mt-4 overflow-hidden rounded-xl border border-slate-200 bg-white">
                                <summary className="min-h-11 cursor-pointer px-4 py-3 text-sm font-semibold text-slate-700 transition hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-teal-600">Source excerpt</summary>
                                <p className="whitespace-pre-wrap break-words border-t border-slate-200 bg-slate-50 px-4 py-3 text-sm leading-6 text-slate-700">{item.sourceText}</p>
                            </details>}
                            {isPending && <div className="mt-4 flex flex-wrap gap-2 border-t border-slate-100 pt-4">
                                {canEdit && <>
                                    <button type="button" disabled={saving} onClick={() => {
                                        setEditingId(item.id);
                                        setEdit({
                                            extractedValue: item.extractedValue ?? "",
                                            dosage: item.dosage ?? "",
                                            frequency: item.frequency ?? "",
                                            labValue: item.labValue ?? "",
                                            unit: item.unit ?? "",
                                            referenceRange: item.referenceRange ?? "",
                                        });
                                    }} className="inline-flex min-h-11 items-center justify-center rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-50">Edit</button>
                                </>}
                                {canApprove && <button type="button" disabled={saving} onClick={() => approve([item.id])} className="inline-flex min-h-11 items-center justify-center rounded-lg bg-emerald-700 px-4 py-2 text-sm font-semibold text-white transition hover:bg-emerald-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-600 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-50">Approve</button>}
                                <button type="button" disabled={saving || loading || Boolean(loadError)} onClick={() => reject([item.id])} className="inline-flex min-h-11 items-center justify-center rounded-lg border border-rose-200 bg-rose-50 px-4 py-2 text-sm font-semibold text-rose-800 transition hover:border-rose-300 hover:bg-rose-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:ring-offset-2 disabled:cursor-wait disabled:opacity-50">Reject</button>
                            </div>}
                        </div>
                    </div>
                </article>;
            })}</div>}
            {!loading && !loadError && selectablePending.length > 0 && <div className="mt-5 flex flex-col gap-2 border-t border-slate-200 pt-4 sm:flex-row sm:flex-wrap"><button type="button" disabled={saving || selected.length === 0} onClick={() => approve(selected)} className="inline-flex min-h-11 items-center justify-center rounded-lg bg-emerald-700 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-emerald-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-600 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50">Approve selected ({selected.length})</button><button type="button" disabled={saving || selected.length === 0} onClick={() => reject(selected)} className="inline-flex min-h-11 items-center justify-center rounded-lg border border-rose-200 bg-white px-4 py-2.5 text-sm font-semibold text-rose-800 transition hover:bg-rose-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50">Reject selected</button></div>}
        </section>
    </div>;
}

export default function MedicalDocuments() {
    const { documentId } = useParams();
    const navigate = useNavigate();
    const [documents, setDocuments] = useState([]);
    const [selectedDocument, setSelectedDocument] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [extractingId, setExtractingId] = useState(null);
    const [searchTerm, setSearchTerm] = useState("");
    const [categoryFilter, setCategoryFilter] = useState("");
    const [statusFilter, setStatusFilter] = useState("");
    const [sortBy, setSortBy] = useState("newest");

    const filteredDocuments = useMemo(() => {
        const query = searchTerm.trim().toLocaleLowerCase();
        const matchingDocuments = documents.filter((document) => {
            const searchableMetadata = [
                document.originalFilename,
                document.description,
                document.category,
                labelFor(document.category),
                document.status,
                labelFor(document.status),
                documentStatuses.find(([status]) => status === document.status)?.[1],
                document.contentType,
                document.extractionMode,
                document.processingMessage,
                document.createdAt,
            ].filter(Boolean).join(" ").toLocaleLowerCase();

            return (!query || searchableMetadata.includes(query))
                && (!categoryFilter || document.category === categoryFilter)
                && (!statusFilter || document.status === statusFilter);
        });

        return matchingDocuments.sort((left, right) => {
            if (sortBy === "filename-asc" || sortBy === "filename-desc") {
                const comparison = (left.originalFilename || "").localeCompare(
                    right.originalFilename || "",
                    undefined,
                    { numeric: true, sensitivity: "base" }
                );
                return sortBy === "filename-asc" ? comparison : -comparison;
            }

            const leftDate = Date.parse(left.createdAt || "");
            const rightDate = Date.parse(right.createdAt || "");
            const leftTimestamp = Number.isNaN(leftDate) ? 0 : leftDate;
            const rightTimestamp = Number.isNaN(rightDate) ? 0 : rightDate;
            return sortBy === "oldest"
                ? leftTimestamp - rightTimestamp
                : rightTimestamp - leftTimestamp;
        });
    }, [documents, searchTerm, categoryFilter, statusFilter, sortBy]);

    const hasActiveFilters = Boolean(searchTerm || categoryFilter || statusFilter);
    const hasActiveControls = hasActiveFilters || sortBy !== "newest";
    const pendingReviewCount = documents.filter(
        (document) => document.status === "REVIEW_REQUIRED"
    ).length;
    const clearFilters = () => {
        setSearchTerm("");
        setCategoryFilter("");
        setStatusFilter("");
        setSortBy("newest");
    };

    const fetchDocumentPage = useCallback(async () => {
        const result = await documentService.list();
        const selected = documentId ? await documentService.get(documentId) : null;
        return { documents: result || [], selected };
    }, [documentId]);

    const load = useCallback(async (showLoading = false) => {
        if (showLoading) {
            setLoading(true);
            setError("");
        }
        try {
            const result = await fetchDocumentPage();
            setDocuments(result.documents);
            setSelectedDocument(result.selected);
            setError("");
        } catch (loadError) {
            setError(safeMessage(loadError, "Medical documents could not be loaded."));
        } finally { setLoading(false); }
    }, [fetchDocumentPage]);

    useEffect(() => {
        let active = true;
        const fetchPage = async () => {
            try {
                const result = await fetchDocumentPage();
                if (!active) return;
                setDocuments(result.documents);
                setSelectedDocument(result.selected);
                setError("");
            } catch (loadError) {
                if (!active) return;
                setError(safeMessage(loadError, "Medical documents could not be loaded."));
            } finally {
                if (active) setLoading(false);
            }
        };
        void fetchPage();
        return () => { active = false; };
    }, [fetchDocumentPage]);

    const open = (id) => navigate(`/patient/documents/${id}/review`);
    const onUploaded = (document) => open(document.id);
    const extract = async (id) => {
        setExtractingId(id);
        try { await documentService.extract(id); await load(true); toast.success("Local extraction finished. Review suggestions before approving."); }
        catch (extractError) { toast.error(safeMessage(extractError, "Document extraction could not start.")); }
        finally { setExtractingId(null); }
    };
    const remove = async (document) => {
        if (!window.confirm(`Delete ${document.originalFilename}? Approved health records will remain, but their source document link will be removed.`)) return;
        try {
            await documentService.remove(document.id);
            toast.success("Document and private file deleted.");
            if (documentId) navigate("/patient/documents");
            else await load(true);
        }
        catch (deleteError) { toast.error(safeMessage(deleteError, "Document could not be deleted.")); }
    };

    const visibleDocument = documentId && String(selectedDocument?.id) === documentId ? selectedDocument : null;
    const isDocumentLoading = loading || Boolean(documentId && !visibleDocument && !error);
    const pageTitle = visibleDocument ? "Review medical document" : "Medical documents";
    return <AppLayout title={pageTitle}>
        <div className="space-y-6">
            {documentId && !visibleDocument ? <section className="rounded-2xl border border-slate-200 bg-white p-5 text-sm shadow-sm sm:p-6" aria-live="polite">
                {isDocumentLoading ? <div className="flex items-center gap-2 text-slate-600"><LoaderCircle className="animate-spin text-teal-700" size={17} /> Loading document…</div> : <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-rose-900">{error || "The requested document could not be loaded."}</div>}
                <Link to="/patient/documents" className="mt-4 inline-flex min-h-10 items-center gap-2 rounded-lg font-semibold text-teal-800 hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600"><ArrowLeft size={16} /> All documents</Link>
            </section> : visibleDocument ? <><Link to="/patient/documents" className="inline-flex min-h-10 items-center gap-2 rounded-lg text-sm font-semibold text-teal-800 hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600"><ArrowLeft size={16} /> All documents</Link><ExtractionReview document={visibleDocument} onRefresh={() => load(true)} /></> : <>
                <header className="relative overflow-hidden rounded-3xl border border-teal-900 bg-gradient-to-br from-teal-950 via-teal-900 to-slate-900 p-6 text-white shadow-sm sm:p-8">
                    <div className="relative max-w-3xl">
                        <div className="mb-4 flex h-11 w-11 items-center justify-center rounded-xl border border-white/15 bg-white/10 text-teal-100"><ShieldCheck size={22} /></div>
                        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-teal-200">Your private health workspace</p>
                        <h1 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">Medical documents</h1>
                        <p className="mt-3 text-sm leading-6 text-teal-50/90 sm:text-base">Keep your reports in one secure place. Local text extraction can suggest explicitly labeled information for your review; nothing is added to your health passport without your approval.</p>
                    </div>
                </header>
                <UploadCard onUploaded={onUploaded} />
                <section className="space-y-3">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                        <div>
                            <h2 className="text-lg font-semibold tracking-tight text-slate-900">Your documents</h2>
                            <p className="mt-0.5 text-sm text-slate-500">Showing {filteredDocuments.length} of {documents.length} documents</p>
                        </div>
                        {pendingReviewCount > 0 && <span className="inline-flex min-h-8 items-center gap-1.5 rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-900"><AlertTriangle size={14} /> {pendingReviewCount} need review</span>}
                        <button type="button" onClick={() => load(true)} className="inline-flex h-10 w-10 items-center justify-center rounded-lg border border-slate-300 bg-white text-slate-600 transition hover:bg-slate-50 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2" aria-label="Refresh documents"><RefreshCw className={loading ? "animate-spin" : ""} size={16} /></button>
                    </div>
                    <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5">
                        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
                            <label className="text-sm font-medium text-slate-700">
                                Search documents
                                <span className="relative mt-1 block">
                                    <Search className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" size={17} />
                                    <input
                                        type="search"
                                        value={searchTerm}
                                        onChange={(event) => setSearchTerm(event.target.value)}
                                        placeholder="Filename, description, metadata"
                                        className="block min-h-11 w-full rounded-lg border border-slate-300 bg-white py-2.5 pl-10 pr-3 text-slate-900 outline-none transition placeholder:text-slate-400 focus:border-teal-700 focus:ring-2 focus:ring-teal-100"
                                    />
                                </span>
                            </label>
                            <label className="text-sm font-medium text-slate-700">
                                Category
                                <select value={categoryFilter} onChange={(event) => setCategoryFilter(event.target.value)} className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-slate-900 outline-none transition focus:border-teal-700 focus:ring-2 focus:ring-teal-100">
                                    <option value="">All categories</option>
                                    {categories.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                                </select>
                            </label>
                            <label className="text-sm font-medium text-slate-700">
                                Document status
                                <select value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)} className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-slate-900 outline-none transition focus:border-teal-700 focus:ring-2 focus:ring-teal-100">
                                    <option value="">All statuses</option>
                                    {documentStatuses.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                                </select>
                            </label>
                            <label className="text-sm font-medium text-slate-700">
                                Sort by
                                <select value={sortBy} onChange={(event) => setSortBy(event.target.value)} className="mt-1 block min-h-11 w-full rounded-lg border border-slate-300 bg-white px-3 py-2.5 text-slate-900 outline-none transition focus:border-teal-700 focus:ring-2 focus:ring-teal-100">
                                    <option value="newest">Newest first</option>
                                    <option value="oldest">Oldest first</option>
                                    <option value="filename-asc">Filename A–Z</option>
                                    <option value="filename-desc">Filename Z–A</option>
                                </select>
                            </label>
                        </div>
                        <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
                            <p className="text-xs leading-5 text-slate-500">Search includes filenames, descriptions, categories, statuses, and available document details.</p>
                            {hasActiveControls && <button type="button" onClick={clearFilters} className="inline-flex min-h-10 items-center gap-1.5 rounded-lg px-3 text-sm font-semibold text-teal-800 transition hover:bg-teal-50 hover:text-teal-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-600 focus-visible:ring-offset-2"><X size={15} /> Clear filters</button>}
                        </div>
                    </div>
                    {loading ? <div className="flex items-center gap-2 rounded-xl border border-slate-200 bg-white p-5 text-sm text-slate-600 shadow-sm"><LoaderCircle className="animate-spin text-teal-700" size={17} /> Loading documents…</div> : error ? <div role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900">{error}<button type="button" onClick={() => load(true)} className="ml-2 min-h-10 font-semibold underline underline-offset-2 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500">Try again</button></div> : <DocumentList documents={filteredDocuments} onOpen={open} onDelete={remove} onExtract={extract} extractingId={extractingId} hasActiveFilters={hasActiveFilters} onClearFilters={clearFilters} />}
                </section>
                <div className="flex items-start gap-3 rounded-xl border border-slate-200 bg-white p-4 text-xs leading-5 text-slate-600 shadow-sm"><ShieldCheck size={17} className="mt-0.5 shrink-0 text-teal-800" /><p>Files are stored outside public static directories and accessed through authenticated, patient-owned routes. External AI processing is disabled. This workflow does not provide medical advice.</p></div>
            </>}
        </div>
    </AppLayout>;
}
