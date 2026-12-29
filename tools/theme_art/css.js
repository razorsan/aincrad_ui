// Usage: node css.js <sao style.css> <out style.css> <alo|underworld>
const fs = require('fs');
const [src, out, t] = process.argv.slice(2);
let s = fs.readFileSync(src, 'utf8');
const esc = x => x.replace(/[.*:]/g, m => '\\' + m);
const set = (sel, prop, val) => {
    const re = new RegExp('(\\n' + esc(sel) + ' \\{[^}]*?(?<![-\\w])' + prop + ': )#[0-9A-Fa-f]+');
    if (!re.test(s)) throw new Error(sel + ' ' + prop);
    s = s.replace(re, '$1' + val);
};
const PALETTES = {
    alo: {
        title: 'ALO',
        panel: ['#E8F7EEF0', '#2E4A3EFF', '#9C6CE6FF', '#6B4FB0FF', '#9C6CE6FF', '#9A7CF0FF'], // fundo, texto, filete, Col, XP, mana
        '*': ['#E8F7EEF0', '#4A6B5CFF'], ':hover': ['#9C6CE6FF', '#FFFFFFFF'], ':disabled': ['#6E8079FF', '#E8F0ECFF'],
        '.confirm': '#5FBF8AFF', '.confirm:hover': '#7FDCA8FF', '.cancel': '#C45A8AFF', '.cancel:hover': '#E07AAAFF',
        '.popup': ['#DCEFE4FF', '#2E4A3EFF'],
        '.hp .very_low': '#B0306AFF', '.hp .low': '#D9468AFF', '.hp .very_damaged': '#E07AD0FF', '.hp .damaged': '#B98CF0FF',
        '.hp .okay': '#7FC9E8FF', '.hp .good': '#6FE3A0FF', '.hp .creative': '#C9F0FFFF',
    },
    medieval: {
        title: 'Medieval',
        panel: ['#D2B98CF5', '#33200EFF', '#5A3A1EFF', '#7A4E10FF', '#4A7FB0FF', '#4A7FB0FF'], // fundo, texto, filete, Col, XP, mana
        '*': ['#C9AE7EF0', '#33200EFF'], ':hover': ['#5A3A1EFF', '#E8D3A2FF'], ':disabled': ['#6A5A46FF', '#D8CCB2FF'],
        '.confirm': '#45633AFF', '.confirm:hover': '#5E7E4EFF', '.cancel': '#6E1414FF', '.cancel:hover': '#8E2424FF',
        '.popup': ['#BFA272FF', '#2A1A0BFF'],
        '.hp .very_low': '#6E0F0FFF', '.hp .low': '#9C1A1AFF', '.hp .very_damaged': '#B5521EFF', '.hp .damaged': '#C9902EFF',
        '.hp .okay': '#A8A24AFF', '.hp .good': '#6E9E3EFF', '.hp .creative': '#8FB8C9FF',
    },
    underworld: {
        title: 'Underworld',
        panel: ['#F6EFDAF5', '#3A2C12FF', '#D4AF37FF', '#8A6A10FF', '#5B8BD3FF', '#5B8BD3FF'], // fundo, texto, filete, Col, XP, mana
        '*': ['#F6EFDAF0', '#5A4520FF'], ':hover': ['#D4AF37FF', '#2A2010FF'], ':disabled': ['#8C8270FF', '#EFE8D6FF'],
        '.confirm': '#3F6FB5FF', '.confirm:hover': '#5B8BD3FF', '.cancel': '#A8323AFF', '.cancel:hover': '#C8505AFF',
        '.popup': ['#EFE6CCFF', '#3A2C12FF'],
        '.hp .very_low': '#8E1B1BFF', '.hp .low': '#C0392BFF', '.hp .very_damaged': '#D9822BFF', '.hp .damaged': '#E3B23CFF',
        '.hp .okay': '#E8D27AFF', '.hp .good': '#F3E9B5FF', '.hp .creative': '#9FD3F0FF',
    },
    sombrio: {
        title: 'Sombrio',
        panel: ['#1C1622F5', '#E8D5B0FF', '#D8963AFF', '#FFD27AFF', '#8A5CE0FF', '#8A5CE0FF'], // fundo, texto, filete, Col, XP, mana
        '*': ['#241C2AF2', '#E8D5B0FF'], ':hover': ['#9E1832FF', '#FFF0D4FF'], ':disabled': ['#3A3442FF', '#8E8698FF'],
        '.confirm': '#B88635FF', '.confirm:hover': '#E0AA4CFF', '.cancel': '#7A1224FF', '.cancel:hover': '#B81D38FF',
        '.popup': ['#1C1622F2', '#E5B054FF'],
        '.hp .very_low': '#570A16FF', '.hp .low': '#851422FF', '.hp .very_damaged': '#B03A20FF', '.hp .damaged': '#D4722AFF',
        '.hp .okay': '#BD1C34FF', '.hp .good': '#D61E3AFF', '.hp .creative': '#A87CE8FF',
    },
};
const P = PALETTES[t];
for (const [sel, v] of Object.entries(P)) {
    if (sel === 'title' || sel === 'panel') continue;
    if (Array.isArray(v)) { set(sel, 'background-color', v[0]); set(sel, 'color', v[1]); }
    else set(sel, 'background-color', v);
}
const [bg, fg, accent, gold, xp, mana] = P.panel;
const panel = `/* Painéis: Perfil, Efeitos/Durabilidade, inventário e popups. Sem isto ficam claros, como no SAO. */
.panel {
    background-color: ${bg};
    color: ${fg};
}

/* Filete, seleção e contorno dos painéis */
.panel .accent {
    background-color: ${accent};
}

/* Saldo de Col */
.panel .gold {
    color: ${gold};
}

/* Barra de XP */
.panel .xp {
    background-color: ${xp};
}

/* Barra de mana do Grimório */
.panel .mana {
    background-color: ${mana};
}

`;
const at = s.search(/\/\* Unused atm \*\/\r?\n\.cursor \{/);
if (at < 0) throw new Error('panel');
s = s.slice(0, at) + panel + s.slice(at);
fs.writeFileSync(out, '/* Tema ' + P.title + ' */\n' + s);
console.log('ok', out);
