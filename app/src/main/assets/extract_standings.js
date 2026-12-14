// Extrae la clasificación de la página pública de ligasfutbolsiete.com ya renderizada.
// Lo usan la app (WebView) y tools/scrape-standings.mjs (Playwright): una sola lógica.
// Devuelve {torneo, grupos:[{grupo, clasificacion:[...]}]} o lanza un error.
(function () {
  function txt(el) { return (el && el.textContent || '').replace(/\s+/g, ' ').trim(); }
  function num(s) {
    var n = parseInt(String(s).replace(/[^\d+-]/g, ''), 10);
    if (isNaN(n)) throw new Error('Número no válido: "' + s + '"');
    return n;
  }
  function groupName(table) {
    var e = table;
    for (var depth = 0; e && depth < 6; depth++, e = e.parentElement) {
      var p = e.previousElementSibling;
      while (p) {
        var t = txt(p);
        if (t && t.length <= 80) return t;
        if (t) break;
        p = p.previousElementSibling;
      }
    }
    return '';
  }
  var torneo = '';
  var all = document.querySelectorAll('h1, h2, h3, h4, p, span, div');
  for (var i = 0; i < all.length; i++) {
    var t = txt(all[i]);
    if (/^Torneo\b/i.test(t) && t.length <= 60 && all[i].children.length === 0) { torneo = t; break; }
  }
  var grupos = [];
  var tables = document.querySelectorAll('table');
  for (var ti = 0; ti < tables.length; ti++) {
    var table = tables[ti];
    var rows = table.querySelectorAll('tbody tr');
    if (!rows.length) continue;
    var clasificacion = [];
    for (var ri = 0; ri < rows.length; ri++) {
      var tds = Array.prototype.filter.call(rows[ri].querySelectorAll('td'), function (td) {
        return td.getAttribute('aria-hidden') !== 'true';
      });
      if (tds.length < 11) throw new Error('Fila con ' + tds.length + ' columnas');
      var link = tds[1].querySelector('a');
      var img = tds[1].querySelector('img');
      var equipo = txt(link) || txt(tds[1]) || (img && img.getAttribute('alt')) || '';
      var ultimos = [];
      var spans = tds[10].querySelectorAll('span');
      for (var si = 0; si < spans.length; si++) {
        if (spans[si].children.length === 0) {
          var r = txt(spans[si]).toUpperCase();
          if (r === 'V' || r === 'E' || r === 'D') ultimos.push(r);
        }
      }
      clasificacion.push({
        posicion: num(txt(tds[0])),
        equipo: equipo,
        puntos: num(txt(tds[2])),
        jugados: num(txt(tds[3])),
        ganados: num(txt(tds[4])),
        empatados: num(txt(tds[5])),
        perdidos: num(txt(tds[6])),
        goles_favor: num(txt(tds[7])),
        goles_contra: num(txt(tds[8])),
        diferencia_goles: num(txt(tds[9])),
        ultimos_resultados: ultimos
      });
    }
    grupos.push({ grupo: groupName(table), clasificacion: clasificacion });
  }
  if (!grupos.length) throw new Error('No se ha encontrado ninguna tabla de clasificación');
  return { torneo: torneo, grupos: grupos };
})()
