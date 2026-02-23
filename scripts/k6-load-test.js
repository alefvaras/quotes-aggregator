/**
 * k6 Performance Test — POST /api/v1/quotes
 *
 * Stages:
 *   1. Ramp up to 50 VUs over 1 minute
 *   2. Hold 50 VUs for 3 minutes (steady state)
 *   3. Spike to 200 VUs for 1 minute
 *   4. Ramp down
 *
 * Thresholds:
 *   - 95th percentile response time < 500ms
 *   - Error rate < 1%
 *   - At least 99% of checks pass
 *
 * Usage:
 *   k6 run --env BASE_URL=http://localhost:8080 --env JWT_TOKEN=<token> scripts/k6-load-test.js
 */

import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Rate, Trend } from 'k6/metrics';
import { uuidv4 } from 'https://jslib.k6.io/k6-utils/1.4.0/index.js';

// ── Custom metrics ───────────────────────────────────────────────────────────
const idempotentResponses = new Counter('idempotent_responses');
const quoteCreatedRate    = new Rate('quote_created_success');
const responseTimeTrend   = new Trend('quote_response_time_ms');

// ── Options ──────────────────────────────────────────────────────────────────
export const options = {
  stages: [
    { duration: '1m',  target: 50  },   // ramp up
    { duration: '3m',  target: 50  },   // steady state
    { duration: '1m',  target: 200 },   // spike
    { duration: '30s', target: 0   },   // ramp down
  ],
  thresholds: {
    http_req_duration: ['p(95)<500', 'p(99)<1000'],
    http_req_failed:   ['rate<0.01'],
    checks:            ['rate>0.99'],
    quote_created_success: ['rate>0.98'],
  },
};

// ── Helpers ──────────────────────────────────────────────────────────────────
const BASE_URL   = __ENV.BASE_URL   || 'http://localhost:8080';
const JWT_TOKEN  = __ENV.JWT_TOKEN  || 'test-token';

const PROVIDERS    = ['Acme Insurance', 'SafeCo', 'Liberty Mutual', 'Allstate'];
const CURRENCIES   = ['USD', 'EUR', 'GBP', 'COP'];
const COVERAGE     = ['BASIC', 'STANDARD', 'FULL', 'PREMIUM'];

function randomItem(arr) {
  return arr[Math.floor(Math.random() * arr.length)];
}

function buildPayload() {
  return JSON.stringify({
    documentId:   `DOC-${Math.floor(Math.random() * 100000)}`,
    provider:     randomItem(PROVIDERS),
    amount:       parseFloat((Math.random() * 5000 + 100).toFixed(2)),
    currency:     randomItem(CURRENCIES),
    coverageType: randomItem(COVERAGE),
  });
}

// ── Default function (VU entrypoint) ─────────────────────────────────────────
export default function () {
  const idempotencyKey = uuidv4();

  const params = {
    headers: {
      'Content-Type':    'application/json',
      'Authorization':   `Bearer ${JWT_TOKEN}`,
      'Idempotency-Key': idempotencyKey,
    },
    timeout: '10s',
  };

  // ── 1. First request — should be 201 ──────────────────────────────────────
  const payload = buildPayload();
  const res1 = http.post(`${BASE_URL}/api/v1/quotes`, payload, params);

  responseTimeTrend.add(res1.timings.duration);

  const created = check(res1, {
    'status is 201 or 200': (r) => r.status === 201 || r.status === 200,
    'has quote id':          (r) => JSON.parse(r.body).id !== undefined,
    'response time < 500ms': (r) => r.timings.duration < 500,
  });

  quoteCreatedRate.add(created);

  // ── 2. Replay same key — should return 200 (idempotent) ───────────────────
  if (res1.status === 201) {
    const res2 = http.post(`${BASE_URL}/api/v1/quotes`, payload, params);

    const isIdempotent = check(res2, {
      'idempotent returns 200': (r) => r.status === 200,
      'idempotent flag true':   (r) => {
        try {
          return JSON.parse(r.body).idempotent === true;
        } catch (_) {
          return false;
        }
      },
    });

    if (isIdempotent) idempotentResponses.add(1);
  }

  sleep(Math.random() * 0.5 + 0.1); // 0.1–0.6s think time
}

// ── Setup (optional: warm up) ─────────────────────────────────────────────────
export function setup() {
  const warmupRes = http.get(`${BASE_URL}/actuator/health`, {
    headers: { 'Authorization': `Bearer ${JWT_TOKEN}` },
  });
  check(warmupRes, { 'service healthy': (r) => r.status === 200 });
}
