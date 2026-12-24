import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "react-hot-toast";
import aiService from "../../services/aiService";

const EmergencyGuidance = () => {

    const navigate = useNavigate();

    const [loading, setLoading] = useState(false);
    const [guidance, setGuidance] = useState(null);

    const generateGuidance = async () => {

        setLoading(true);

        try {

            const response =
                await aiService.generateEmergencyGuidance();

            setGuidance(response);

            toast.success("Rule-based emergency information generated.");

        } catch (error) {

            const message =
                error?.response?.data?.message ||
                "Unable to generate emergency information.";

            toast.error(message);

        } finally {

            setLoading(false);

        }
    };

    return (
        <div className="min-h-screen bg-gray-50">

            {/* Header */}
            <header className="bg-white border-b">

                <div className="max-w-6xl mx-auto px-6 py-5 flex items-center justify-between gap-4">

                    <div>

                        <button
                            type="button"
                            onClick={() =>
                                navigate("/dashboard")
                            }
                            className="text-sm text-gray-500 hover:text-gray-900 mb-2"
                        >
                            ← Back to Dashboard
                        </button>

                        <h1 className="text-2xl font-bold">
                            Emergency Information
                        </h1>

                        <p className="text-gray-500 mt-1">
                            Rule-based organization of recorded health information
                        </p>

                    </div>

                </div>

            </header>

            <main className="max-w-6xl mx-auto px-6 py-10">

                {/* Initial Screen */}
                {!guidance && (

                    <div className="bg-white rounded-2xl border p-8">

                        <p className="text-sm font-semibold text-blue-600 mb-3">
                            RULE-BASED INFORMATION REVIEW
                        </p>

                        <h2 className="text-3xl font-bold">
                            Generate Emergency Information
                        </h2>

                        <p className="text-gray-600 mt-4 max-w-3xl leading-7">
                        This page organizes available health-profile information and patient-entered or patient-approved records. Missing information is not treated as a negative finding. It is not a diagnosis, clinical assessment, or triage decision.
                        </p>

                        <button
                            type="button"
                            onClick={generateGuidance}
                            disabled={loading}
                            className="mt-6 px-6 py-3 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50"
                        >
                            {loading
                            ? "Generating information..."
                            : "Generate emergency information"}
                        </button>

                    </div>

                )}

                {/* Results */}
                {guidance && (

                    <div className="space-y-6">

                        {/* Patient Overview */}
                        <div className="bg-white rounded-2xl border p-6">

                            <p className="text-sm text-gray-500">
                                Emergency Health Passport
                            </p>

                            <h2 className="text-2xl font-bold mt-1">
                                {guidance.patientName}
                            </h2>

                            <p className="text-gray-700 mt-4 leading-7">
                                {guidance.overallGuidance}
                            </p>

                        </div>

                        {/* Information requiring attention */}
                        <GuidanceSection
                            title="Information Requiring Attention"
                            subtitle="Important recorded or missing information to review"
                            items={guidance.immediatePrecautions}
                            emptyMessage="No specific information checks identified."
                        />

                        {/* Medical information grid */}
                        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">

                            <GuidanceSection
                                title="Allergy Information"
                                items={guidance.allergyWarnings}
                                emptyMessage="Allergy information is not documented; absence is not confirmed."
                            />

                            <GuidanceSection
                                title="Condition Considerations"
                                items={guidance.conditionConsiderations}
                                emptyMessage="No chronic condition considerations available."
                            />

                            <GuidanceSection
                                title="Medication Information"
                                items={guidance.medicationWarnings}
                                emptyMessage="No current medication information."
                            />

                            <GuidanceSection
                                title="Blood Group Precautions"
                                items={guidance.bloodGroupPrecautions}
                                emptyMessage="No blood group information available."
                            />

                        </div>

                        {/* Information Checks */}
                        <div className="bg-white rounded-2xl border p-6">

                            <h2 className="text-xl font-bold mb-2">
                                Information Checks
                            </h2>

                            <p className="text-gray-500 mb-5">
                                Neutral checks for completeness and information verification.
                            </p>

                            <div className="space-y-3">

                                {guidance.priorityActions?.map(
                                    (action, index) => (

                                        <div
                                            key={index}
                                            className="flex gap-4 border rounded-xl p-4"
                                        >

                                            <div className="flex-shrink-0 w-8 h-8 rounded-full bg-blue-100 text-blue-700 flex items-center justify-center font-semibold">
                                                {index + 1}
                                            </div>

                                            <p className="text-gray-700 pt-1">
                                                {action}
                                            </p>

                                        </div>

                                    )
                                )}

                            </div>

                        </div>

                        {/* Disclaimer */}
                        <div className="border border-yellow-200 bg-yellow-50 rounded-2xl p-5">

                            <h3 className="font-semibold mb-2">
                                Important Information Disclaimer
                            </h3>

                            <p className="text-sm text-gray-700 leading-6">
                                {guidance.disclaimer}
                            </p>

                        </div>

                        {/* Actions */}
                        <div className="flex flex-wrap gap-4">

                            <button
                                type="button"
                                onClick={generateGuidance}
                                disabled={loading}
                                className="px-5 py-3 rounded-xl bg-blue-600 text-white font-semibold hover:bg-blue-700 disabled:opacity-50"
                            >
                                {loading
                                    ? "Refreshing..."
                                    : "Refresh Guidance"}
                            </button>

                            <button
                                type="button"
                                onClick={() =>
                                    navigate("/dashboard")
                                }
                                className="px-5 py-3 rounded-xl border font-semibold hover:bg-gray-100"
                            >
                                Back to Dashboard
                            </button>

                        </div>

                    </div>

                )}

            </main>

        </div>
    );
};


const GuidanceSection = ({
    title,
    subtitle,
    items,
    emptyMessage,
}) => {

    return (
        <div className="bg-white rounded-2xl border p-6">

            <h2 className="text-xl font-bold">
                {title}
            </h2>

            {subtitle && (
                <p className="text-gray-500 mt-2 mb-5">
                    {subtitle}
                </p>
            )}

            {!subtitle && (
                <div className="mb-5" />
            )}

            {items && items.length > 0 ? (

                <div className="space-y-3">

                    {items.map((item, index) => (

                        <div
                            key={index}
                            className="bg-gray-50 border rounded-xl p-4"
                        >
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


export default EmergencyGuidance;