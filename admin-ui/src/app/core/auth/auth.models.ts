export const ROLES = ['ADMIN', 'MECHANIC', 'WAREHOUSE', 'CASHIER'] as const;

export type Role = (typeof ROLES)[number];

export interface CurrentUser {
  username: string;
  fullName: string;
  roles: Role[];
  tokenExpiresAt: string;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface TokenResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  expiresAt: string;
  user: CurrentUser;
}

export interface Session {
  accessToken: string;
  expiresAt: string;
  user: CurrentUser;
}
