import axiosClient from "../api/axiosClient";

const root = "/api/v1/patients/documents";

const documentService = {
    list: async () => (await axiosClient.get(root)).data,
    get: async (documentId) => (await axiosClient.get(`${root}/${documentId}`)).data,
    upload: async (file, category, description, onUploadProgress) => {
        const body = new FormData();
        body.append("file", file);
        body.append("category", category);
        if (description?.trim()) body.append("description", description.trim());
        return (await axiosClient.post(root, body, {
            onUploadProgress,
        })).data;
    },
    download: async (documentId) => (await axiosClient.get(`${root}/${documentId}/content`, { responseType: "blob" })).data,
    remove: async (documentId) => axiosClient.delete(`${root}/${documentId}`),
    extract: async (documentId) => (await axiosClient.post(`${root}/${documentId}/extract`)).data,
    extractions: async (documentId) => (await axiosClient.get(`${root}/${documentId}/extractions`)).data,
    updateExtraction: async (documentId, extractionId, data) =>
        (await axiosClient.patch(`${root}/${documentId}/extractions/${extractionId}`, data)).data,
    approve: async (documentId, extractionIds) =>
        (await axiosClient.post(`${root}/${documentId}/approve`, { extractionIds })).data,
    reject: async (documentId, extractionIds) =>
        (await axiosClient.post(`${root}/${documentId}/reject`, { extractionIds })).data,
};

export default documentService;
