// Builds the paper as a Word file in the layout of a preprint, one column: node build.js
// The text is in chapters/*.js (Italian first, by the user's choice: decision M76); each exports a list of blocks:
//   {h1: 'title'} {h2: 'title'} {p: 'text'} {bullets: ['text', ...]} {quote: 'text'}
//   {table: {caption, widths: [fractions], head: [...], rows: [[...], ...], align: ['l'|'r', ...]}}
// Inline marks in a text: `code`, **bold**, *italic*. Sections and tables are numbered here, not by hand.
const fs = require('fs')
const path = require('path')
const {
  Document, Packer, Paragraph, TextRun, Table, TableRow, TableCell, Header, Footer, PageNumber, AlignmentType,
  BorderStyle, WidthType, LevelFormat, HeadingLevel, ShadingType,
} = require('docx')

const META = {
  title: 'Migrare per intero un’applicazione mainframe con agenti: metodo, misure e prova sul caso CardDemo',
  authors: 'Lorenzo Toscano',
  affiliation: '[affiliazione da indicare]',
  note: 'Preprint. Bozza di lavoro, non sottoposta a revisione paritaria.',
  abstract: '[Da scrivere alla fine del lavoro.]',
  keywords: '[Da definire.]',
  out: 'paper-it.docx',
}
const CHAPTERS = ['01-problema-e-caso.js', '02-principi-del-metodo.js', '03-preparazione.js']
const REFERENCES = require('./chapters/references.js')

const FONT = 'Times New Roman', MONO = 'Courier New'
const BODY = 22                       // half-points: 11 pt
const WIDTH = 11906 - 2 * 1440        // A4, margins of one inch

function runs(text, base = {}) {
  const out = []
  for (const part of text.split(/(`[^`]+`|\*\*[^*]+\*\*|\*[^*]+\*)/).filter(Boolean)) {
    if (part.startsWith('`')) out.push(new TextRun({ ...base, text: part.slice(1, -1), font: MONO, size: (base.size || BODY) - 3 }))
    else if (part.startsWith('**')) out.push(new TextRun({ ...base, text: part.slice(2, -2), bold: true }))
    else if (part.startsWith('*')) out.push(new TextRun({ ...base, text: part.slice(1, -1), italics: true }))
    else out.push(new TextRun({ ...base, text: part }))
  }
  return out
}

const para = (text, opts = {}) => new Paragraph({
  alignment: AlignmentType.JUSTIFIED, spacing: { after: 120, line: 276 }, ...opts, children: runs(text, opts.run || {}),
})

const NONE = { style: BorderStyle.NONE, size: 0, color: 'FFFFFF' }
const RULE = { style: BorderStyle.SINGLE, size: 8, color: '000000' }
const THIN = { style: BorderStyle.SINGLE, size: 4, color: '000000' }

function table(t, number) {
  const widths = t.widths.map((f) => Math.round(f * WIDTH))
  widths[widths.length - 1] += WIDTH - widths.reduce((a, b) => a + b, 0)
  const cell = (text, i, head, last) => new TableCell({
    width: { size: widths[i], type: WidthType.DXA },
    margins: { top: 50, bottom: 50, left: 80, right: 80 },
    shading: { type: ShadingType.CLEAR, fill: 'FFFFFF' },
    borders: { left: NONE, right: NONE, top: head ? RULE : NONE, bottom: head ? THIN : last ? RULE : NONE },
    children: [new Paragraph({
      alignment: (t.align || [])[i] === 'r' ? AlignmentType.RIGHT : AlignmentType.LEFT,
      spacing: { after: 0 }, children: runs(String(text), { size: 19, bold: head }),
    })],
  })
  const rows = [new TableRow({ tableHeader: true, children: t.head.map((h, i) => cell(h, i, true, false)) })]
  t.rows.forEach((r, k) => rows.push(new TableRow({ cantSplit: true, children: r.map((c, i) => cell(c, i, false, k === t.rows.length - 1)) })))
  return [
    new Paragraph({ alignment: AlignmentType.LEFT, keepNext: true, spacing: { before: 200, after: 80 },
      children: [new TextRun({ text: `Tabella ${number}. `, bold: true, size: 20 }), ...runs(t.caption, { size: 20 })] }),
    new Table({ width: { size: WIDTH, type: WidthType.DXA }, columnWidths: widths, rows }),
    new Paragraph({ spacing: { after: 160 }, children: [] }),
  ]
}

function body() {
  const out = []
  let h1 = 0, h2 = 0, tables = 0
  for (const file of CHAPTERS) {
    for (const b of require(path.join(__dirname, 'chapters', file))) {
      if (b.h1) { h1 += 1; h2 = 0; out.push(new Paragraph({ heading: HeadingLevel.HEADING_1, children: [new TextRun(`${h1}  ${b.h1}`)] })) }
      else if (b.h2) { h2 += 1; out.push(new Paragraph({ heading: HeadingLevel.HEADING_2, children: [new TextRun(`${h1}.${h2}  ${b.h2}`)] })) }
      else if (b.p) out.push(para(b.p))
      else if (b.quote) out.push(para(b.quote, { indent: { left: 567, right: 567 }, run: { italics: true } }))
      else if (b.bullets) b.bullets.forEach((t) => out.push(para(t, { numbering: { reference: 'bullets', level: 0 }, spacing: { after: 60, line: 276 } })))
      else if (b.table) { tables += 1; out.push(...table(b.table, tables)) }
      else throw new Error('unknown block: ' + JSON.stringify(b).slice(0, 80))
    }
  }
  out.push(new Paragraph({ heading: HeadingLevel.HEADING_1, children: [new TextRun('Riferimenti')] }))
  REFERENCES.forEach((r, i) => out.push(para(`[${i + 1}] ${r}`, { alignment: AlignmentType.LEFT, indent: { left: 400, hanging: 400 }, run: { size: 20 } })))
  return out
}

const centered = (text, run, after) => new Paragraph({ alignment: AlignmentType.CENTER, spacing: { after }, children: [new TextRun({ text, ...run })] })
const front = [
  centered(META.title, { bold: true, size: 34 }, 240),
  centered(META.authors, { size: 24 }, 60),
  centered(META.affiliation, { size: 20, italics: true }, 60),
  centered(META.note, { size: 20 }, 360),
  centered('Sintesi', { bold: true, size: 22 }, 100),
  para(META.abstract, { indent: { left: 567, right: 567 }, run: { size: 20 } }),
  new Paragraph({ indent: { left: 567, right: 567 }, spacing: { after: 360 },
    children: [new TextRun({ text: 'Parole chiave: ', bold: true, size: 20 }), new TextRun({ text: META.keywords, size: 20 })] }),
]

const heading = (size, before) => ({ run: { font: FONT, size, bold: true, color: '000000' }, paragraph: { spacing: { before, after: 120 }, keepNext: true } })
const doc = new Document({
  creator: META.authors, title: META.title, language: 'it-IT',
  styles: {
    default: { document: { run: { font: FONT, size: BODY, language: { value: 'it-IT' } } }, heading1: heading(28, 360), heading2: heading(24, 240) },
  },
  numbering: { config: [{ reference: 'bullets', levels: [{ level: 0, format: LevelFormat.BULLET, text: '•', alignment: AlignmentType.LEFT,
    style: { paragraph: { indent: { left: 500, hanging: 250 } } } }] }] },
  sections: [{
    properties: { page: { size: { width: 11906, height: 16838 }, margin: { top: 1440, bottom: 1440, left: 1440, right: 1440 } } },
    headers: { default: new Header({ children: [new Paragraph({ alignment: AlignmentType.RIGHT, children: [new TextRun({ text: 'Preprint, bozza di lavoro', size: 18, italics: true })] })] }) },
    footers: { default: new Footer({ children: [new Paragraph({ alignment: AlignmentType.CENTER, children: [new TextRun({ children: [PageNumber.CURRENT], size: 18 })] })] }) },
    children: [...front, ...body()],
  }],
})

Packer.toBuffer(doc).then((buffer) => {
  fs.writeFileSync(path.join(__dirname, META.out), buffer)
  console.log(`paper: ${META.out} written (${buffer.length} bytes)`)
})
