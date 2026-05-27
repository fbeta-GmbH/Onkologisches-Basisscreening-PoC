declare module 'lforms-loader' {
  export function loadLForms(version?: string, styleCallback?: () => void, lhcFormsSource?: string): Promise<string>;
  export function loadLatestLForms(): Promise<string>;
}

interface Window {
  LForms: {
    Util: {
      addFormToPage(formDefinition: unknown, formContainer: HTMLElement | string, options?: Record<string, unknown>): Promise<unknown> | unknown;
      checkValidity(formElement?: HTMLElement | string): unknown[] | null;
      getFormFHIRData(resourceType: string, fhirVersion: string, formDataSource?: HTMLElement | string | unknown, options?: Record<string, unknown>): unknown;
    };
  };
}
