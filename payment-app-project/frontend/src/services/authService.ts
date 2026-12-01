import { api } from "./api";
import type {
  ActivateAccountRequest,
  AuthResponse,
  AuthStatus,
  AuthUser,
  LoginRequest,
} from "../types/Auth";

export const authService = {
  async status(identifier: string): Promise<AuthStatus> {
    const { data } = await api.get<AuthStatus>("/auth/status", { params: { identifier } });
    return data;
  },

  async requestOtp(identifier: string): Promise<{ message: string }> {
    const { data } = await api.post<{ message: string }>("/auth/request-otp", { identifier });
    return data;
  },

  async activate(request: ActivateAccountRequest): Promise<AuthResponse> {
    const { data } = await api.post<AuthResponse>("/auth/activate", request);
    return data;
  },

  async login(request: LoginRequest): Promise<AuthResponse> {
    const { data } = await api.post<AuthResponse>("/auth/login", request);
    return data;
  },

  async me(): Promise<AuthUser> {
    const { data } = await api.get<AuthUser>("/auth/me");
    return data;
  },

  async grantAdmin(phoneNumber: string): Promise<AuthUser> {
    const { data } = await api.post<AuthUser>("/auth/grant-admin", { phoneNumber });
    return data;
  },
};
