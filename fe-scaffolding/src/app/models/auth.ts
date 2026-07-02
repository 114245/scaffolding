export interface LoginRequest {
  username: string;
  password: string;
}

export interface RegistroRequest {
  username: string;
  password: string;
}

export interface TokenResponse {
  token: string;
  username: string;
}

export interface UsuarioResponse {
  id: number;
  username: string;
}
