import { deploymentEnv, routes } from '@vercel/config/v1';
// Each Vercel environment must explicitly select its API server.
const variable = process.env.VERCEL_ENV === 'preview' ? 'PREVIEW_BACKEND_URL' : 'BACKEND_URL';
const value = process.env.VERCEL_ENV === 'preview' ? process.env.PREVIEW_BACKEND_URL : process.env.BACKEND_URL;
if (!value) throw new Error(`Set ${variable} to this environment's HTTPS Spring server origin before deploying.`);
const backend = new URL(value);
if (backend.protocol !== 'https:' || backend.username || backend.password || backend.pathname !== '/' || backend.search || backend.hash) {
  throw new Error(`${variable} must be an HTTPS origin without credentials, path, query, or fragment.`);
}
export const config = {
  framework: 'vite',
  buildCommand: 'npm run build',
  outputDirectory: 'dist',
  rewrites: [
    routes.rewrite('/api/:path*', `${deploymentEnv(variable)}/api/:path*`),
    { source: '/(.*)', destination: '/index.html' },
  ],
  headers: [
    { source: '/api/:path*', headers: [{ key: 'Cache-Control', value: 'no-store' }] },
    { source: '/(.*)', headers: [{ key: 'X-Content-Type-Options', value: 'nosniff' }, { key: 'Referrer-Policy', value: 'strict-origin-when-cross-origin' }, { key: 'X-Frame-Options', value: 'DENY' }] },
  ],
};
