import { Sparkles } from "lucide-react";

import { useNavigate } from "react-router-dom";
import { useAuth } from "../../../context/AuthContext";

const DashboardHero = ({ profile, loading, error }) => {

    const navigate = useNavigate();
    const { user } = useAuth();

    const firstName =
        user?.fullName?.trim().split(" ")[0] || "there";

    return (
        <section className="relative overflow-hidden rounded-3xl border border-teal-900 bg-gradient-to-br from-teal-950 via-teal-900 to-slate-900 p-6 text-white shadow-sm sm:p-8">

            {/* Background decoration */}
            <div className="absolute -right-20 -top-24 h-64 w-64 rounded-full bg-teal-400/10 blur-3xl" />

            <div className="absolute -bottom-24 left-1/3 h-52 w-52 rounded-full bg-emerald-400/10 blur-3xl" />

            <div className="relative grid gap-8 lg:grid-cols-[1fr_auto] lg:items-center">

                {/* Left Content */}
                <div>

                    <div className="mb-4 inline-flex items-center gap-2 rounded-full border border-teal-200/20 bg-teal-200/10 px-3 py-1.5">

                        <Sparkles className="h-4 w-4 text-teal-200" />

                        <span className="text-xs font-medium text-teal-100">
                            Your patient dashboard
                        </span>

                    </div>

                    <h2 className="max-w-2xl text-3xl font-bold tracking-tight md:text-4xl">

                        Welcome back, {firstName}

                    </h2>

                    <p className="mt-4 max-w-2xl text-sm leading-6 text-slate-300 md:text-base">

                        Review your emergency information and keep your
                        patient-approved health details organized.

                    </p>

                    <div className="mt-6 flex flex-col gap-3 sm:flex-row">
                        <button
                            type="button"
                            onClick={() =>
                                navigate("/ai/insights")
                            }
                            className="inline-flex min-h-11 items-center justify-center gap-2 rounded-xl border border-white/20 bg-white/10 px-5 py-3 font-semibold text-white transition hover:bg-white/15 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white focus-visible:ring-offset-2 focus-visible:ring-offset-teal-900"
                        >

                            <Sparkles className="h-5 w-5 text-teal-200" />

                            AI Health Insights

                        </button>

                    </div>

                </div>

                {/* Profile status */}
                <div className="min-w-[250px] rounded-2xl border border-white/15 bg-white/5 p-5 backdrop-blur-sm">

                    <div className="flex items-start justify-between gap-4">

                        <div>

                            <p className="text-xs font-medium uppercase tracking-wider text-slate-400">
                                Health Profile Status
                            </p>

                            <div className="mt-3 flex items-center gap-2">

                                <span className={`h-2.5 w-2.5 rounded-full ${
                                    loading || error
                                        ? "bg-amber-400"
                                        : profile
                                        ? "bg-emerald-400"
                                        : "bg-amber-400"
                                }`} />

                                <span className="font-bold text-slate-100">
                                    {loading
                                        ? "CHECKING PROFILE"
                                        : error
                                            ? "STATUS UNAVAILABLE"
                                        : profile
                                            ? "PROFILE FOUND"
                                            : "PROFILE NEEDED"}
                                </span>

                            </div>

                        </div>

                    </div>

                    <p className="mt-5 border-t border-white/10 pt-4 text-xs leading-5 text-slate-400">

                        {loading
                            ? "Checking the saved profile before suggesting a next step."
                            : error
                                ? "The dashboard cannot confirm profile status. Open the profile to review it."
                                : profile
                                    ? "Use the checklist below to see which details are recorded or not yet provided."
                                    : "Create a health profile before generating an emergency QR code."}

                    </p>

                </div>

            </div>

        </section>
    );
};

export default DashboardHero;
