import axiosClient from "../api/axiosClient";

const patientService = {

    getProfile: async () => {
        const response = await axiosClient.get(
            "/api/v1/patients/profile"
        );

        return response.data;
    },

    createOrUpdateProfile: async (data) => {
        const response = await axiosClient.post(
            "/api/v1/patients/profile",
            data
        );

        return response.data;
    },

    getMedicalHistory: async (category) => {
        const response = await axiosClient.get("/api/v1/patients/medical-history", {
            params: category ? { category } : undefined,
        });
        return response.data;
    },
    createMedicalHistoryEntry: async (data) => (await axiosClient.post("/api/v1/patients/medical-history", data)).data,
    updateMedicalHistoryEntry: async (id, data) => (await axiosClient.put(`/api/v1/patients/medical-history/${id}`, data)).data,
    deleteMedicalHistoryEntry: async (id) => axiosClient.delete(`/api/v1/patients/medical-history/${id}`),

    getFamilyHealth: async () => (await axiosClient.get("/api/v1/patients/family-health")).data,
    createFamilyRecord: async (data) => (await axiosClient.post("/api/v1/patients/family-health", data)).data,
    updateFamilyRecord: async (id, data) => (await axiosClient.put(`/api/v1/patients/family-health/${id}`, data)).data,
    deleteFamilyRecord: async (id) => axiosClient.delete(`/api/v1/patients/family-health/${id}`),

    getEmergencyContacts: async () => (await axiosClient.get("/api/v1/patients/emergency-contacts")).data,
    createEmergencyContact: async (data) => (await axiosClient.post("/api/v1/patients/emergency-contacts", data)).data,
    updateEmergencyContact: async (id, data) => (await axiosClient.put(`/api/v1/patients/emergency-contacts/${id}`, data)).data,
    deleteEmergencyContact: async (id) => axiosClient.delete(`/api/v1/patients/emergency-contacts/${id}`),
};

export default patientService;
