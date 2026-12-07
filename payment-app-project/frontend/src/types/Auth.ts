import type { MemberType } from "./User";

export interface AuthUser {
  id: number;
  fullName: string;
  phoneNumber: string | null;
  email: string | null;
  memberType: MemberType | null;
  admin: boolean;
  superAdmin: boolean;
}

export interface AuthStatus {
  registered: boolean;
  activated: boolean;
}

export interface LoginRequest {
  identifier: string;
  password: string;
}

export interface RequestOtpRequest {
  identifier: string;
}

export interface ActivateAccountRequest {
  identifier: string;
  otp: string;
  password: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  user: AuthUser;
}
