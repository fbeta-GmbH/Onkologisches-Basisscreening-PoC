import axios, { AxiosError } from 'axios';

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api',
  headers: { 'Content-Type': 'application/json' }
});

export function apiStatus(error: unknown): number | undefined {
  return (error as AxiosError)?.response?.status;
}

export function apiMessage(error: unknown): string {
  const data = (error as AxiosError<{ message?: string }>)?.response?.data;
  return data?.message ?? 'Unbekannter Fehler';
}
