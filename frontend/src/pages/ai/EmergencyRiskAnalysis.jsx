import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "react-hot-toast";
import aiService from "../../services/aiService";

const EmergencyRiskAnalysis = () => {

    const navigate = useNavigate();

    const [loading, setLoading] = useState(false);
    const [analysis, setAnalysis] = useState(null);

    const generateAnalysis = async () => {

        setLoading(true);

        try {

            const response =
                await aiService.generateEmergencyRisk();

            setAnalysis(response);

            toast.success("Rule-based information review generated.");

        } catch (error) {

            const message =
                error?.response?.data?.message ||
                "Unable to generate the health information review.";

            toast.error(message);

        } finally {

            setLoading(false);

        }
    };

    return (
        <div className="min-h-screen bg-gray-50">

            {/* Header */}
            <header className="bg-white border-b">

                <div className="max-w-6xl mx-auto px-6 py-5 flex items-center justify-between">

                    <div>

                        <button
                            type="button"
                            onClick={() => navigate("/dashboard")}
                            className="text-sm text-gray-500 hover:text-gray-900 mb-2"
                        >
                            ← Back to Dashboard
                        </button>

                        <h1 className="text-2xl font-bold">
                            Emergency Health Information Review
                        </h1>

                        <p className="text-gray-500 mt-1">
                            Rule-based overview of recorded information and missing details
                        </p>

                    </div>

                </div>

            </header>

            <main className="max-w-6xl mx-auto px-6 py-10">

                {/* Introduction */}
                {!analysis && (

                    <div className="bg-white rounded-2xl border p-8">

                        <div className="max-w-2xl">

                            <p className="text-sm font-semibold text-purple-600 mb-3">
                                RULE-BASED INFORMATION REVIEW
                            </p>

                            <h2 className="text-3xl font-bold">
                                Review emergency health information
                            </h2>

                            <p className="text-gray-600 mt-4 leading-7">
                                Review information from your health profile and patient-entered or patient-approved records. Missing information is shown separately and is not treated as a negative finding. This review does not assign risk, severity, or triage classifications.
                            </p>

                            <button
                                type="button"
                                onClick={generateAnalysis}
                                disabled={loading}
                                className="mt-6 px-6 py-3 rounded-xl bg-purple-600 text-white font-semibold hover:bg-purple-700 disabled:opacity-50"
                            >
                                {loading
                                    ? "Preparing information review..."
                                    : "Generate information review"}
                            </button>

                        </div>

                    </div>

                )}

                {/* Analysis Results */}
                {analysis && (

                    <div className="space-y-6">

                        {/* Top Summary */}
                        <div className="bg-white rounded-2xl border p-6">

                            <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-6">

                                <div>

                                    <p className="text-sm text-gray-500">
                                        Patient
                                    </p>

                                    <h2 className="text-2xl font-bold mt-1">
                                        {analysis.patientName}
                                    </h2>

                                    <p className="text-gray-600 mt-2">
                                        Automated rule-based organization; not a clinical assessment or triage decision
                                    </p>

                                </div>

                            </div>

                        </div>

                        {/* Rule-based overview */}
                        <div className="bg-white rounded-2xl border p-6">

                            <p className="text-sm font-semibold text-purple-600 mb-2">
                                RULE-BASED OVERVIEW
                            </p>

                            <h2 className="text-xl font-bold mb-3">
                                What is documented
                            </h2>

                            <p className="text-gray-700 leading-7">
                                {analysis.aiAssessment}
                            </p>

                        </div>

                        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">

                            {/* Recorded information */}
                            <div className="bg-white rounded-2xl border p-6">

                                <h2 className="text-xl font-bold mb-5">
                                    Recorded Health Information
                                </h2>

                                {analysis.criticalFactors?.length > 0 ? (

                                    <div className="space-y-3">

                                        {analysis.criticalFactors.map(
                                            (factor, index) => (

                                                <div
                                                    key={index}
                                                    className="border rounded-xl p-4 bg-gray-50"
                                                >
                                                    <p className="font-medium">
                                                        {factor}
                                                    </p>
                                                </div>

                                            )
                                        )}

                                    </div>

                                ) : (

                                    <p className="text-gray-500">
                                        No supported health information is documented; this does not confirm its absence.
                                    </p>

                                )}

                            </div>

                            <div className="bg-white rounded-2xl border border-amber-200 p-6">

                                <h2 className="text-xl font-bold mb-5">
                                    Information Not Documented
                                </h2>

                                {analysis.informationGaps?.length > 0 ? (

                                    <div className="space-y-3">
                                        {analysis.informationGaps.map((gap, index) => (
                                            <div
                                                key={index}
                                                className="border border-amber-200 rounded-xl p-4 bg-amber-50"
                                            >
                                                <p className="font-medium text-amber-950">
                                                    {gap}
                                                </p>
                                            </div>
                                        ))}
                                    </div>

                                ) : (

                                    <p className="text-gray-600">
                                        No information gaps were identified in the reviewed fields. This does not confirm the information is complete or clinically assessed.
                                    </p>

                                )}

                            </div>

                            {/* Recommended Actions */}
                            <div className="bg-white rounded-2xl border p-6">

                                <h2 className="text-xl font-bold mb-5">
                                    Information Checks
                                </h2>

                                <div className="space-y-3">

                                    {analysis.recommendedActions?.map(
                                        (action, index) => (

                                            <div
                                                key={index}
                                                className="flex gap-3 border rounded-xl p-4"
                                            >

                                                <div className="flex-shrink-0 w-7 h-7 rounded-full bg-purple-100 text-purple-700 flex items-center justify-center font-semibold">
                                                    {index + 1}
                                                </div>

                                                <p className="text-gray-700">
                                                    {action}
                                                </p>

                                            </div>

                                        )
                                    )}

                                </div>

                            </div>

                        </div>

                        {/* Disclaimer */}
                        <div className="rounded-2xl border border-yellow-200 bg-yellow-50 p-5">

                            <h3 className="font-semibold mb-2">
                                Important Information
                            </h3>

                            <p className="text-sm text-gray-700 leading-6">
                                {analysis.disclaimer}
                            </p>

                        </div>

                        {/* Actions */}
                        <div className="flex flex-wrap gap-4">

                            <button
                                type="button"
                                onClick={generateAnalysis}
                                disabled={loading}
                                className="px-5 py-3 rounded-xl bg-purple-600 text-white font-semibold hover:bg-purple-700 disabled:opacity-50"
                            >
                                {loading ? "Refreshing..." : "Refresh review"}
                            </button>

                            <button
                                type="button"
                                onClick={() => navigate("/dashboard")}
                                className="px-5 py-3 rounded-xl border font-semibold hover:bg-gray-50"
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

export default EmergencyRiskAnalysis;