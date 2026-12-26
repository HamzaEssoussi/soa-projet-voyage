export const UTILISATEURS = {
  client1: { motDePasse: 'client1-pass', role: 'Client', compte: 'TN001' },
  client2: { motDePasse: 'client2-pass', role: 'Client (solde faible)', compte: 'TN002' },
  admin: { motDePasse: 'admin-pass', role: 'Administrateur', compte: 'TN001' },
  compagnie: { motDePasse: 'compagnie-pass', role: 'Compagnie aérienne' },
  hotelier: { motDePasse: 'hotelier-pass', role: 'Hôtelier' },
}

/** Tous les appels passent ici : ils sont aussi inscrits dans le journal affiché à l'écran. */
export async function appeler(journal, utilisateur, methode, url, { corps, entetes = {} } = {}) {
  const headers = { Accept: 'application/json, application/problem+json', ...entetes }
  // Le catalogue est public : envoyer un identifiant inconnu du service provoquerait un 401
  const catalogue = methode === 'GET' && (url.startsWith('/v/') || url.startsWith('/h/'))
  if (utilisateur && !catalogue) {
    headers.Authorization = 'Basic ' + btoa(`${utilisateur}:${UTILISATEURS[utilisateur].motDePasse}`)
  }
  if (corps) headers['Content-Type'] = 'application/json'

  let reponse
  try {
    reponse = await fetch(url, {
      method: methode,
      headers,
      body: corps ? JSON.stringify(corps) : undefined,
      credentials: 'omit', // évite la fenêtre de connexion du navigateur sur un 401
      cache: 'no-store',
    })
  } catch {
    reponse = new Response('{"detail":"Serveur injoignable"}', { status: 503 })
  }

  const texte = await reponse.text()
  let donnees = texte
  try {
    donnees = texte ? JSON.parse(texte) : null
  } catch {
    // réponse non JSON : affichée telle quelle
  }
  const resultat = {
    ok: reponse.ok,
    statut: reponse.status,
    donnees,
    etag: reponse.headers.get('ETag'),
    total: Number(reponse.headers.get('X-Total-Count') ?? 0),
  }
  journal({
    heure: new Date().toLocaleTimeString('fr-FR'),
    utilisateur: utilisateur ?? 'anonyme',
    methode,
    url,
    entetes,
    corps,
    ...resultat,
    correlation: reponse.headers.get('X-Correlation-ID'),
  })
  return resultat
}
