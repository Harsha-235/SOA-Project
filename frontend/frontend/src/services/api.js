import axios from "axios";

const rawBaseUrl =
  import.meta.env.VITE_API_BASE_URL ||
  "https://archivalia-api-gateway.onrender.com";

const api = axios.create({
  baseURL: rawBaseUrl.trim().replace(/\/+$/, ""),
  headers: {
    "Content-Type": "application/json",
  },
});

api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem("archivalia_token");

    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }

    return config;
  },
  (error) => Promise.reject(error)
);

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const message = error.response?.data?.message || "";

    if (status === 403 && message.toLowerCase().includes("suspended")) {
      localStorage.removeItem("archivalia_token");
      window.location.href = "/login";
    }

    return Promise.reject(error);
  }
);

export default api;