import type { Client, Photo, Visit } from '../api/clients'
import type { StaffMember } from '../api/me'

/*
 * Made-up sample data for `npm run dev:mock` and component tests. No real people.
 * Photos are flat colour swatches standing in for real before/after pictures.
 */

const swatch = (colour: string) =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 3 4"><rect width="3" height="4" fill="${colour}"/></svg>`,
  )}`

type SeedPhoto = Omit<Photo, 'visitId'>
type SeedVisit = Omit<Visit, 'clientId' | 'clientRating' | 'stylistId' | 'photos'> & { photos: SeedPhoto[] }

const photo = (id: string, kind: Photo['kind'], colour: string, takenAt: string): SeedPhoto => ({
  id,
  kind,
  contentType: 'image/svg+xml',
  url: swatch(colour),
  takenAt,
})

export const staff: StaffMember[] = [
  { id: '0193a1c1-0000-7000-8000-000000000001', displayName: 'Jess' },
  { id: '0193a1c1-0000-7000-8000-000000000002', displayName: 'Sam' },
]

export const me = {
  staffId: staff[0].id,
  email: 'jess@example.com',
  displayName: 'Jess',
  role: 'STYLIST' as const,
  salon: { id: '0193a1c0-0000-7000-8000-000000000001', name: 'Rosehip Hair', plan: 'TRIAL' },
}

export const ids = {
  priya: '0193a1c2-0000-7000-8000-000000000001',
  ava: '0193a1c2-0000-7000-8000-000000000002',
  marcus: '0193a1c2-0000-7000-8000-000000000003',
  leila: '0193a1c2-0000-7000-8000-000000000004',
  grace: '0193a1c2-0000-7000-8000-000000000005',
}

export const clients: Client[] = [
  {
    id: ids.priya,
    fullName: 'Priya Nair',
    email: 'priya@example.com',
    phone: '07700 900214',
    hairType: 'WAVY',
    hairNotes: 'Fine but dense, natural level 5. Ties it up for work, so keep it past the shoulders.',
    photoConsent: true,
    photoConsentAt: '2026-06-10T11:00:00Z',
  },
  {
    id: ids.ava,
    fullName: 'Ava Thompson',
    email: null,
    phone: '07700 900381',
    hairType: 'STRAIGHT',
    hairNotes: null,
    photoConsent: true,
    photoConsentAt: '2026-12-09T11:00:00Z',
  },
  {
    id: ids.marcus,
    fullName: 'Marcus Okafor',
    email: 'marcus@example.com',
    phone: null,
    hairType: 'COILY',
    hairNotes: 'Booked a first consultation.',
    photoConsent: false,
    photoConsentAt: null,
  },
  {
    id: ids.leila,
    fullName: 'Leila Haddad',
    email: null,
    phone: '07700 900127',
    hairType: 'CURLY',
    hairNotes: 'Cut dry, curl by curl. No heat styling.',
    photoConsent: true,
    photoConsentAt: '2026-09-02T11:00:00Z',
  },
  {
    id: ids.grace,
    fullName: 'Grace Kim',
    email: 'grace@example.com',
    phone: null,
    hairType: 'STRAIGHT',
    hairNotes: 'Prefers no photos.',
    photoConsent: false,
    photoConsentAt: null,
  },
]

/** Visits by client id, newest first. */
const seedVisits: Record<string, SeedVisit[]> = {
  [ids.priya]: [
    {
      id: '0193a1c3-0000-7000-8000-000000000104',
      visitedAt: '2026-12-02T11:00:00Z',
      styleName: 'Balayage refresh and trim',
      services: ['HIGHLIGHTS', 'COLOUR', 'CUT'],
      colourFormula: 'Lightener 1:2 with 20 vol, 35 min\nToner 9.1 + 9.12 with 10 vol, 20 min',
      productsUsed: 'Purple shampoo, bond mask',
      notes: 'Wants less orange at the ends. Keep length past the shoulders.',
      stylistName: 'Jess',
      photos: [
        photo('p104b', 'BEFORE', '#8a6646', '2026-12-02T10:05:00Z'),
        photo('p104a', 'AFTER', '#b8976f', '2026-12-02T12:30:00Z'),
      ],
    },
    {
      id: '0193a1c3-0000-7000-8000-000000000103',
      visitedAt: '2026-10-14T11:00:00Z',
      styleName: 'Root touch-up',
      services: ['COLOUR', 'CUT'],
      colourFormula: '6.3 + 6.0 equal parts, 20 vol, 35 min',
      productsUsed: null,
      notes: 'Blended the root so the balayage grows out softly. Long layers, 2 cm off.',
      stylistName: 'Jess',
      photos: [photo('p103a', 'AFTER', '#7a5a3f', '2026-10-14T12:30:00Z')],
    },
    {
      id: '0193a1c3-0000-7000-8000-000000000102',
      visitedAt: '2026-08-26T11:00:00Z',
      styleName: 'Full balayage',
      services: ['HIGHLIGHTS', 'COLOUR'],
      colourFormula: 'Lightener 1:2 with 20 vol, 40 min\nToner 8.3 with 10 vol, 20 min',
      productsUsed: 'Bond builder in the mix',
      notes: 'Lifted cleanly to 8. Some warmth left at the ends, as expected.',
      stylistName: 'Sam',
      photos: [photo('p102a', 'AFTER', '#8c6443', '2026-08-26T13:00:00Z')],
    },
    {
      id: '0193a1c3-0000-7000-8000-000000000101',
      visitedAt: '2026-06-10T11:00:00Z',
      styleName: 'Cut with curtain fringe',
      services: ['CUT'],
      colourFormula: null,
      productsUsed: 'Light leave-in',
      notes: 'First visit. Thinking about going lighter for summer.',
      stylistName: null,
      photos: [photo('p101a', 'AFTER', '#4a3426', '2026-06-10T12:00:00Z')],
    },
  ],
  [ids.ava]: [
    {
      id: '0193a1c3-0000-7000-8000-000000000201',
      visitedAt: '2026-12-09T11:00:00Z',
      styleName: 'Blunt bob',
      services: ['CUT', 'STYLING'],
      colourFormula: null,
      productsUsed: 'Smoothing cream',
      notes: null,
      stylistName: 'Sam',
      photos: [],
    },
  ],
  [ids.leila]: [
    {
      id: '0193a1c3-0000-7000-8000-000000000402',
      visitedAt: '2026-11-21T11:00:00Z',
      styleName: 'Curly shape-up',
      services: ['CUT', 'TREATMENT'],
      colourFormula: null,
      productsUsed: 'Curl cream, deep conditioner',
      notes: 'More volume on top this time.',
      stylistName: 'Jess',
      photos: [photo('p402a', 'AFTER', '#2e2018', '2026-11-21T12:30:00Z')],
    },
    {
      id: '0193a1c3-0000-7000-8000-000000000401',
      visitedAt: '2026-09-02T11:00:00Z',
      styleName: 'Curly cut',
      services: ['CUT'],
      colourFormula: null,
      productsUsed: null,
      notes: 'First visit.',
      stylistName: 'Jess',
      photos: [],
    },
  ],
  [ids.grace]: [
    {
      id: '0193a1c3-0000-7000-8000-000000000501',
      visitedAt: '2026-11-14T11:00:00Z',
      styleName: 'Gloss and trim',
      services: ['COLOUR', 'CUT'],
      colourFormula: 'Clear gloss, 10 vol, 20 min',
      productsUsed: null,
      notes: null,
      stylistName: 'Sam',
      photos: [],
    },
  ],
}

export const visitsByClient: Record<string, Visit[]> = Object.fromEntries(
  Object.entries(seedVisits).map(([clientId, visits]) => [
    clientId,
    visits.map((v) => ({
      ...v,
      clientId,
      clientRating: null,
      stylistId: staff.find((s) => s.displayName === v.stylistName)?.id ?? null,
      photos: v.photos.map((p) => ({ ...p, visitId: v.id })),
    })),
  ]),
)

/** A swatch standing in for an uploaded or generated picture. */
export function swatchUrl(colour: string) {
  return swatch(colour)
}
