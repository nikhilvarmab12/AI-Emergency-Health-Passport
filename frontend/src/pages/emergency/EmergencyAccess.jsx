import { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import { toast } from "react-hot-toast";
import emergencyService from "../../services/emergencyService";

const EmergencyAccess = () => {

    const { token } = useParams();

    const [passportState, setPassportState] = useState(null);
    const [guidanceState, setGuidanceState] = useState(null);

    const currentPassportState =
        passportState?.token === token ? passportState : null;
    const currentGuidanceState =
        guidanceState?.token === token ? guidanceState : null;
    const passport = currentPassportState?.data || null;
    const guidance = currentGuidanceState?.data || null;
    const loading = !currentPassportState || currentPassportState.loading;
    const guidanceLoading =
        !currentGuidanceState || currentGuidanceState.loading;
    const error = currentPassportState?.error || "";
    const guidanceError = currentGuidanceState?.error || "";

useEffect(() => {
    let isMounted = true;

    const fetchPassport = async () => {
        try {
            const result = await emergencyService.getEmergencyAccess(token);
            if (isMounted) {
                setPassportState({
                    token,
                    data: result,
                    error: "",
                    loading: false,
                });
            }
        } catch (requestError) {
            if (isMounted) {
                const message =
                    requestError?.response?.data?.message ||
                    "Unable to access Emergency Health Passport.";
                setPassportState({
                    token,
                    data: null,
                    error: message,
                    loading: false,
                });
                toast.error(message);
            }
        }
    };

    const fetchGuidance = async () => {
        try {
            const result = await emergencyService.getEmergencyGuidance(token);
            if (isMounted) {
                setGuidanceState({
                    token,
                    data: result,
                    error: "",
                    loading: false,
                });
            }
        } catch (requestError) {
            if (isMounted) {
                setGuidanceState({
                    token,
                    data: null,
                    error: requestError?.response?.data?.message ||
                        "Emergency guidance is currently unavailable.",
                    loading: false,
                });
            }
        }
    };

    if (token) {
        void fetchPassport();
        void fetchGuidance();
    }

    return () => {
        isMounted = false;
    };
}, [token]);
if (!token) {
    return (
        <div className="min-h-screen flex items-center justify-center bg-gray-50">
            <div className="text-center">
                <h1 className="text-2xl font-bold mb-2">
                    Emergency Passport Unavailable
                </h1>
                <p className="text-gray-600">
                    Invalid or missing emergency access token.
                </p>
            </div>
        </div>
    );
}

    if (loading) {

        return (
            <div className="min-h-screen flex items-center justify-center bg-gray-50">
                <p className="text-lg font-medium">
                    Loading Emergency Health Passport...
                </p>
            </div>
        );
    }

    if (error || !passport) {

        return (
            <div className="min-h-screen flex items-center justify-center px-4 bg-gray-50">

                <div className="text-center max-w-md">

                    <div className="text-5xl mb-4">⚠️</div>

                    <h1 className="text-3xl font-bold mb-3">
                        Emergency Passport Unavailable
                    </h1>

                    <p className="text-gray-600">
                        {error || "Invalid or inactive emergency access token."}
                    </p>

                </div>

            </div>
        );
    }

    return (
        <div className="min-h-screen bg-gray-50">

            {/* Emergency Header */}
            <header className="bg-red-600 text-white">

                <div className="max-w-6xl mx-auto px-4 md:px-6 py-5">

                    <p className="text-sm font-semibold uppercase tracking-wider text-red-100">
                        Emergency Medical Information
                    </p>

                    <h1 className="text-2xl md:text-3xl font-bold mt-1">
                        🚨 Emergency Health Passport
                    </h1>

                    <p className="text-red-100 mt-2">
                        Critical patient information for emergency medical care
                    </p>

                </div>

            </header>

            <main className="max-w-6xl mx-auto px-4 md:px-6 py-8 space-y-6">

                {/* Patient Information */}
                <section className="bg-white rounded-2xl border shadow-sm overflow-hidden">

                    <div className="p-6 border-b">

                        <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">

                            <div>
                                <p className="text-sm text-gray-500">
                                    Patient
                                </p>

                                <h2 className="text-2xl font-bold">
                                    {passport.patientName}
                                </h2>
                            </div>

                            <div className="bg-red-50 border border-red-100 rounded-xl px-5 py-3">

                                <p className="text-xs text-red-600 font-medium">
                                    BLOOD GROUP
                                </p>

                                <p className="text-2xl font-bold text-red-700">
                                    {passport.bloodGroup?.trim().toLowerCase() === "unknown"
                                        ? "Unknown (not recorded)"
                                        : passport.bloodGroup || "Not available"}
                                </p>
                                {passport.bloodGroupSource && (
                                    <p className="mt-1 text-xs text-red-800">
                                        Source: {passport.bloodGroupSource}
                                    </p>
                                )}

                            </div>

                        </div>

                    </div>

                    <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4 p-6">

                        <MedicalItem
                            title="Allergies"
                            value={passport.allergies}
                            important
                        />

                        <MedicalItem
                            title="Chronic Diseases"
                            value={passport.chronicDiseases}
                        />

                        <MedicalItem
                            title="Current Medications"
                            value={passport.currentMedications}
                        />

                        <MedicalItem
                            title="Previous Surgeries"
                            value={passport.previousSurgeries}
                        />

                        <MedicalItem
                            title="Emergency Contact"
                            value={
                                passport.emergencyContactName
                                    ? `${passport.emergencyContactName} (${passport.emergencyContactRelation || "Relation not specified"})`
                                    : null
                            }
                            source="Patient-entered profile information"
                        />

                        <MedicalItem
                            title="Emergency Contact Phone"
                            value={passport.emergencyContactPhone}
                            source="Patient-entered profile information"
                        />

                    </div>

                    <div className="px-6 pb-6">

                        <div className="bg-gray-50 border rounded-xl p-5">

                            <h3 className="font-semibold mb-2">
                                Medical Notes
                            </h3>

                            <p className="text-gray-700">
                                {passport.medicalNotes ||
                                    "No medical notes available."}
                            </p>
                            {passport.medicalNotes && (
                                <p className="mt-2 text-xs text-gray-500">
                                    Source: Patient-entered profile information
                                </p>
                            )}

                        </div>

                    </div>

                </section>

                {/* Rule-based emergency information */}
                <section className="bg-white rounded-2xl border shadow-sm overflow-hidden">

                    <div className="p-6 border-b flex flex-col md:flex-row md:items-center md:justify-between gap-4">

                        <div>

                            <p className="text-sm font-semibold text-blue-600 uppercase tracking-wide">
                                Rule-based Decision Support
                            </p>

                            <h2 className="text-2xl font-bold mt-1">
                                Emergency Information
                            </h2>

                            <p className="text-gray-500 mt-2">
                                Rule-based organization of recorded information; not a diagnosis or triage decision
                            </p>

                        </div>

                    </div>

                    <div className="p-6">

                        {guidanceLoading && (
                            <p className="text-gray-500">
                                Preparing rule-based emergency information...
                            </p>
                        )}

                        {!guidanceLoading && guidanceError && (
                            <div className="border border-yellow-200 bg-yellow-50 rounded-xl p-5">

                                <h3 className="font-semibold">
                                    Emergency Information Temporarily Unavailable
                                </h3>

                                <p className="text-gray-700 mt-1">
                                    {guidanceError}
                                </p>

                            </div>
                        )}

                        {!guidanceLoading && guidance && (
                            <div className="space-y-6">

                                {/* Available information overview */}
                                <div className="bg-blue-50 border border-blue-100 rounded-xl p-5">

                                    <h3 className="font-semibold mb-2">
                                        Available Information Overview
                                    </h3>

                                    <p className="text-gray-700 leading-7">
                                        {guidance.overallGuidance}
                                    </p>

                                </div>

                                {/* Immediate Precautions */}
                                <GuidanceList
                                    title="📌 Information Requiring Attention"
                                    items={guidance.immediatePrecautions}
                                    emptyMessage="No specific information checks identified."
                                    numbered
                                />

                                {/* Recorded information grid */}
                                <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">

                                    <GuidanceList
                                        title="⚠️ Allergy Information"
                                        items={guidance.allergyWarnings}
                                        emptyMessage="Allergy information is not documented; absence is not confirmed."
                                    />

                                    <GuidanceList
                                        title="🩺 Condition Considerations"
                                        items={guidance.conditionConsiderations}
                                        emptyMessage="No condition considerations available."
                                    />

                                    <GuidanceList
                                        title="💊 Medication Information"
                                        items={guidance.medicationWarnings}
                                        emptyMessage="No medication information available."
                                    />

                                    <GuidanceList
                                        title="🩸 Blood Group Information"
                                        items={guidance.bloodGroupPrecautions}
                                        emptyMessage="No blood group information available."
                                    />

                                </div>

                                {/* Information Checks */}
                                <GuidanceList
                                    title="📋 Information Checks"
                                    items={guidance.priorityActions}
                                    emptyMessage="No additional information checks available."
                                    numbered
                                />

                                {/* Disclaimer */}
                                <div className="bg-yellow-50 border border-yellow-200 rounded-xl p-5">

                                    <h3 className="font-semibold mb-2">
                                        Important Information Disclaimer
                                    </h3>

                                    <p className="text-sm text-gray-700 leading-6">
                                        {guidance.disclaimer}
                                    </p>

                                </div>

                            </div>
                        )}

                    </div>

                </section>

                {/* Footer */}
                <footer className="text-center text-sm text-gray-500 py-4">

                    This Emergency Health Passport organizes available health information for review.
                    Healthcare professionals must independently verify all information.

                </footer>

            </main>

        </div>
    );
};


const MedicalItem = ({ title, value, important = false, source }) => {

    return (
        <div
            className={`rounded-xl border p-4 ${
                important
                    ? "bg-red-50 border-red-100"
                    : "bg-gray-50"
            }`}
        >

            <p className="text-sm text-gray-500 mb-1">
                {title}
            </p>

            <p
                className={`font-semibold ${
                    important ? "text-red-700" : "text-gray-900"
                }`}
            >
                {value || "Not available"}
            </p>
            {value && source && (
                <p className="mt-2 text-xs text-gray-500">Source: {source}</p>
            )}

        </div>
    );
};



const GuidanceList = ({
    title,
    items,
    emptyMessage,
    numbered = false,
}) => {

    return (
        <div className="border rounded-xl p-5">

            <h3 className="text-lg font-bold mb-4">
                {title}
            </h3>

            {items && items.length > 0 ? (

                <div className="space-y-3">

                    {items.map((item, index) => (

                        <div
                            key={index}
                            className="flex gap-3 bg-gray-50 rounded-lg p-4"
                        >

                            {numbered ? (

                                <div className="flex-shrink-0 w-7 h-7 rounded-full bg-blue-100 text-blue-700 flex items-center justify-center text-sm font-bold">
                                    {index + 1}
                                </div>

                            ) : (

                                <div className="flex-shrink-0 mt-2 w-2 h-2 rounded-full bg-blue-500" />

                            )}

                            <p className="text-gray-700">
                                {item}
                            </p>

                        </div>

                    ))}

                </div>

            ) : (

                <p className="text-gray-500">
                    {emptyMessage}
                </p>

            )}

        </div>
    );
};


export default EmergencyAccess;