// The app's tsconfig has no Node types; tests only need Node's File (see setup.ts).
declare module 'node:buffer' {
  export const File: typeof globalThis.File
}
