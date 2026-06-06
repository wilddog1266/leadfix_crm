export type ApiFieldError = {
  field: string;
  message: string;
};

export type ApiResponse<T> = {
  success: boolean;
  data: T;
  message: string | null;
  timestamp: string;
};

export type ApiErrorPayload = {
  success: false;
  code?: string;
  message?: string;
  path?: string;
  errors?: ApiFieldError[];
  timestamp?: string;
};

export type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
};
