export const getBloodGroupChecklistStatus = (value) => {
    if (value === null || value === undefined || String(value).trim() === "") {
        return "Not provided";
    }

    return String(value).trim().toLowerCase() === "unknown"
        ? "Needs attention"
        : "Provided";
};
