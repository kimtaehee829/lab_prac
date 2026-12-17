import { afterEach, expect, it, vi } from 'vitest';
afterEach(() => { vi.unstubAllEnvs(); vi.resetModules(); });
it('refuses to send a preview deployment to the production backend by fallback', async () => {
  vi.stubEnv('VERCEL_ENV', 'preview'); vi.stubEnv('BACKEND_URL', 'https://production.example.com'); vi.stubEnv('PREVIEW_BACKEND_URL', '');
  await expect(import('../vercel.mjs')).rejects.toThrow('PREVIEW_BACKEND_URL');
});
it('uses the explicit preview origin and puts API forwarding before the SPA fallback', async () => {
  vi.stubEnv('VERCEL_ENV', 'preview'); vi.stubEnv('PREVIEW_BACKEND_URL', 'https://preview.example.com/');
  const { config } = await import('../vercel.mjs');
  expect(config.rewrites[0]).toEqual({ source: '/api/:path*', destination: '$PREVIEW_BACKEND_URL/api/:path*', env: ['PREVIEW_BACKEND_URL'] });
  expect(config.rewrites[1].destination).toBe('/index.html');
});
it('rejects embedded credentials and non-HTTPS backend destinations', async () => {
  vi.stubEnv('VERCEL_ENV', 'production'); vi.stubEnv('BACKEND_URL', 'http://user:password@example.com');
  await expect(import('../vercel.mjs')).rejects.toThrow('HTTPS origin');
});
