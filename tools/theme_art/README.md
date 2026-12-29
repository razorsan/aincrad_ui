# Gerador das texturas dos temas

Os temas ALO, Underworld, Medieval e Sombrio são gerados por código a partir das texturas do SAO (com o sprite sheet `sombrio_sheet.png` para o Sombrio).
O atlas mantém o layout do SAO, porque os fragmentos da HUD e o menu leem regiões fixas dele.
As formas mais visíveis são redesenhadas, e o resto é recolorido.

- `Paint.java`: desenha `gui.png`, `entities.png` e `slot.png` de um tema. Cada tema tem a sua função (`alo`, `underworld`, `medieval`, `sombrio`).
- `Bars.java`: desenha `bars.png`, a moldura e o preenchimento das barras de mana e estamina (`java tools/theme_art/Bars.java medieval $A/textures/medieval/bars.png`). A cor do preenchimento fica no `health_box.xml` do tema.
- `css.js`: gera o `style.css` do tema com as cores do menu e das barras de vida (tabela `PALETTES`).
- `Crop.java`: recorta e amplia um pedaço de um PNG para conferir o resultado.

Para gerar de novo um tema (o Java do launcher já serve), a partir da raiz do repo:

```
A=common/src/main/resources/assets/saoui
java tools/theme_art/Paint.java medieval $A/textures/sao/gui.png $A/textures/sao/entities.png $A/themes/sao/textures/slot.png \
     $A/textures/medieval/gui.png $A/textures/medieval/entities.png $A/themes/medieval/textures/slot.png
node tools/theme_art/css.js $A/themes/sao/style.css $A/themes/medieval/style.css medieval
```

Regiões do `gui.png` (unidades de 256; a imagem tem 1024 px, 4 px por unidade):

| Região (x, y, w, h) | O que é |
|---|---|
| 0, 0, 16, 15 | emblema à esquerda da placa do nome |
| 16, 0, 5, 15 | faixa esticada embaixo do nome |
| 21, 0, 234, 15 | moldura da vida; a barra entra em +2, +3 com 215 × 9 |
| 0, 188, 215, 9 | preenchimento da vida (branco, a HUD pinta a cor); a fome lê as linhas 193 a 195 |
| 117, 197, 99, 3 | barra de vida da party |
| 1, 26, 20, 20 | botão redondo do menu (branco, o menu pinta com a cor do style.css) |

No `entities.png` (512 px, 2 px por unidade), o preenchimento da vida dos mobs fica em y 0 a 30 e a moldura em y 30 a 60.
