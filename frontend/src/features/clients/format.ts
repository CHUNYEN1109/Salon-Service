import type { HairType, PhotoKind, Service } from '../../api/clients'

const longDate = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'long', year: 'numeric' })
const shortDate = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })

/** "2 December 2026" (long) or "2 Dec 2026" (short), in the browser's time zone. */
export function formatDate(iso: string, style: 'long' | 'short' = 'long') {
  return (style === 'long' ? longDate : shortDate).format(new Date(iso))
}

const serviceLabels: Record<Service, string> = {
  CUT: 'Cut',
  COLOUR: 'Colour',
  HIGHLIGHTS: 'Highlights',
  PERM: 'Perm',
  STRAIGHTENING: 'Straightening',
  TREATMENT: 'Treatment',
  STYLING: 'Styling',
  EXTENSIONS: 'Extensions',
}

export function formatServices(services: Service[]) {
  return services.map((s) => serviceLabels[s]).join(', ')
}

const hairTypeLabels: Record<HairType, string> = {
  STRAIGHT: 'Straight hair',
  WAVY: 'Wavy hair',
  CURLY: 'Curly hair',
  COILY: 'Coily hair',
}

export function hairTypeLabel(hairType: HairType) {
  return hairTypeLabels[hairType]
}

const photoKindLabels: Record<PhotoKind, string> = {
  BEFORE: 'Before',
  AFTER: 'After',
  REFERENCE: 'Reference',
  AI_SOURCE: 'Style ideas photo',
}

export function photoKindLabel(kind: PhotoKind) {
  return photoKindLabels[kind]
}
