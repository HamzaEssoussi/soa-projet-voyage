import { useCallback, useEffect, useState } from 'react'
import { appeler, UTILISATEURS } from './api.js'

const ONGLETS = ['Catalogue', 'Réserver', 'Réservations', 'Partenaires', 'Administration']

export default function App() {
  const [utilisateur, setUtilisateur] = useState('client1')
  const [onglet, setOnglet] = useState('Catalogue')
  const [journal, setJournal] = useState([])
  const api = useCallback(
    (methode, url, options, qui = utilisateur) =>
      appeler((ligne) => setJournal((j) => [ligne, ...j].slice(0, 40)), qui, methode, url, options),
    [utilisateur],
  )
  const Ecran = { Catalogue, Réserver, Réservations, Partenaires, Administration }[onglet]

  return (
    <>
      <header>
        <h1>Tour Operator</h1>
        <label>
          Connecté en tant que{' '}
          <select value={utilisateur} onChange={(e) => setUtilisateur(e.target.value)}>
            {Object.entries(UTILISATEURS).map(([nom, u]) => (
              <option key={nom} value={nom}>{nom} — {u.role}</option>
            ))}
          </select>
        </label>
      </header>
      <nav>
        {ONGLETS.map((o) => (
          <button key={o} className={o === onglet ? 'actif' : ''} onClick={() => setOnglet(o)}>{o}</button>
        ))}
      </nav>
      <main>
        <section>
          <Ecran key={utilisateur} api={api} utilisateur={utilisateur} />
        </section>
        <Journal lignes={journal} vider={() => setJournal([])} />
      </main>
    </>
  )
}

function Journal({ lignes, vider }) {
  return (
    <aside>
      <h2>Échanges HTTP <button onClick={vider}>Vider</button></h2>
      {lignes.length === 0 && <p>Les requêtes et leurs réponses s'affichent ici.</p>}
      {lignes.map((l, i) => (
        <details key={lignes.length - i} open={i === 0}>
          <summary>
            <span className={`code ${l.ok || l.statut === 304 ? 'ok' : 'ko'}`}>{l.statut}</span> {l.methode} {l.url}
          </summary>
          <small>{l.heure} · {l.utilisateur} {l.correlation && `· corrélation ${l.correlation}`}</small>
          <pre>{JSON.stringify(
            { requete: { entetes: l.entetes, corps: l.corps }, reponse: { etag: l.etag, corps: l.donnees } },
            null, 2)}</pre>
        </details>
      ))}
    </aside>
  )
}

/** Résumé lisible du dernier résultat. */
function Message({ r }) {
  if (!r) return null
  const d = r.donnees
  return (
    <p className={`message ${r.ok ? 'ok' : 'ko'}`}>
      <strong>{r.statut}</strong> {d?.detail ?? (d?.statut ? `Réservation ${d.statut}` : r.ok ? 'Opération réussie' : 'Échec')}
    </p>
  )
}

/** Collection paginée. */
function usePage(api, url, taille = 5) {
  const [page, setPage] = useState(0)
  const [etat, setEtat] = useState({ lignes: [], total: 0, erreur: null })
  const charger = useCallback(async () => {
    const r = await api('GET', `${url}?page=${page}&size=${taille}`)
    setEtat(r.ok ? { lignes: r.donnees, total: r.total, erreur: null } : { lignes: [], total: 0, erreur: r })
  }, [api, url, page, taille])
  useEffect(() => { charger() }, [charger])
  const pages = Math.max(1, Math.ceil(etat.total / taille))
  const barre = (
    <div className="pages">
      <button disabled={page === 0} onClick={() => setPage(page - 1)}>Précédent</button>
      <span>Page {page + 1} / {pages} ({etat.total} au total)</span>
      <button disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}>Suivant</button>
    </div>
  )
  return { ...etat, charger, barre }
}

function Catalogue({ api }) {
  const vols = usePage(api, '/v/api/v1/vols')
  const chambres = usePage(api, '/h/api/v1/chambres')
  return (
    <>
      <h2>Vols</h2>
      <table>
        <thead><tr><th>Vol</th><th>Date</th><th>Trajet</th><th>Places</th><th>Prix</th><th>État</th></tr></thead>
        <tbody>{vols.lignes.map((v) => (
          <tr key={v.numero + v.dateDepart}>
            <td>{v.numero}</td><td>{v.dateDepart}</td><td>{v.origine} → {v.destination}</td>
            <td>{v.nombreSiegesDispo}/{v.nombreSieges}</td><td>{v.prix}</td><td>{v.annule ? 'Annulé' : 'Ouvert'}</td>
          </tr>
        ))}</tbody>
      </table>
      {vols.barre}
      <h2>Chambres</h2>
      <table>
        <thead><tr><th>N°</th><th>Type</th><th>Capacité</th><th>Stock</th><th>Prix / nuit</th><th>État</th></tr></thead>
        <tbody>{chambres.lignes.map((c) => (
          <tr key={c.id}>
            <td>{c.id}</td><td>{c.type}</td><td>{c.capacite}</td><td>{c.nombreTotal}</td><td>{c.prixNuit}</td>
            <td>{c.retiree ? 'Retirée' : 'Proposée'}</td>
          </tr>
        ))}</tbody>
      </table>
      {chambres.barre}
    </>
  )
}

const cleDe = (v) => `${v.numero}|${v.dateDepart}`
const plusJours = (date, n) => new Date(Date.parse(date) + n * 86400000).toISOString().slice(0, 10)

function useVolsEtChambres(api) {
  const [donnees, setDonnees] = useState({ vols: [], chambres: [] })
  useEffect(() => {
    Promise.all([api('GET', '/v/api/v1/vols?size=100'), api('GET', '/h/api/v1/chambres?size=100')])
      .then(([v, c]) => setDonnees({ vols: v.ok ? v.donnees : [], chambres: c.ok ? c.donnees : [] }))
  }, [api])
  return donnees
}

function Réserver({ api, utilisateur }) {
  const { vols, chambres } = useVolsEtChambres(api)
  const [f, setF] = useState({ aller: '', retour: '', chambreId: 2, nuits: 3, places: 2, chambres: 1 })
  const [envoi, setEnvoi] = useState(null)
  const [resultat, setResultat] = useState(null)
  const champ = (nom) => ({ value: f[nom], onChange: (e) => setF({ ...f, [nom]: e.target.value }) })
  const aller = vols.find((v) => cleDe(v) === f.aller) ?? vols[0]
  const retours = aller
    ? vols.filter((v) => v.origine === aller.destination && v.destination === aller.origine && v.dateDepart > aller.dateDepart)
    : []
  const retour = retours.find((v) => cleDe(v) === f.retour)

  async function envoyer(corps, cle) {
    setEnvoi({ corps, cle })
    setResultat(await api('POST', '/o/api/v1/reservations', { corps, entetes: { 'Idempotency-Key': cle } }))
  }

  function reserver(e) {
    e.preventDefault()
    // Avec un retour : l'hôtel se termine la veille ou le jour du vol retour
    const dateDepart = retour ? retour.dateDepart : plusJours(aller.dateDepart, Number(f.nuits))
    envoyer({
      compte: UTILISATEURS[utilisateur].compte ?? '',
      numeroVol: aller.numero,
      dateVol: aller.dateDepart,
      places: Number(f.places),
      chambreId: Number(f.chambreId),
      dateArrivee: aller.dateDepart,
      dateDepart,
      chambres: Number(f.chambres),
      ...(retour && { numeroVolRetour: retour.numero, dateVolRetour: retour.dateDepart }),
    }, crypto.randomUUID?.() ?? String(Date.now()))
  }

  if (!aller) return <p>Chargement du catalogue…</p>
  const option = (v) => (
    <option key={cleDe(v)} value={cleDe(v)}>
      {v.numero} {v.origine}→{v.destination} le {v.dateDepart} ({v.prix})
    </option>
  )
  return (
    <form onSubmit={reserver}>
      <h2>Nouvelle réservation</h2>
      <label>Vol aller<select {...champ('aller')}>{vols.map(option)}</select></label>
      <label>Vol retour
        <select {...champ('retour')}><option value="">Aller simple</option>{retours.map(option)}</select>
      </label>
      <label>Chambre
        <select {...champ('chambreId')}>
          {chambres.map((c) => <option key={c.id} value={c.id}>{c.type} ({c.prixNuit} / nuit)</option>)}
        </select>
      </label>
      {!retour && <label>Nuits<input type="number" min="1" max="30" {...champ('nuits')} /></label>}
      <label>Voyageurs<input type="number" min="1" max="9" {...champ('places')} /></label>
      <label>Nombre de chambres<input type="number" min="1" max="5" {...champ('chambres')} /></label>
      <button>Réserver</button>
      {envoi && (
        <button type="button" onClick={() => envoyer(envoi.corps, envoi.cle)}>
          Renvoyer la même demande (idempotence)
        </button>
      )}
      <Message r={resultat} />
      {resultat?.donnees?.id && (
        <p>Référence {resultat.donnees.id} · vols {resultat.donnees.prixVol} · hôtel {resultat.donnees.prixHotel}</p>
      )}
    </form>
  )
}

function Réservations({ api }) {
  const liste = usePage(api, '/o/api/v1/reservations')
  const [resultat, setResultat] = useState(null)

  async function annuler(id, element) {
    setResultat(await api('POST', `/o/api/v1/reservations/${id}/annulations`, { corps: { element } }))
    liste.charger()
  }

  return (
    <>
      <h2>Réservations <button onClick={liste.charger}>Actualiser</button></h2>
      <Message r={liste.erreur ?? resultat} />
      {liste.lignes.map((r) => (
        <article key={r.id}>
          <h3>{r.numeroVol} le {r.dateVol}{r.numeroVolRetour && ` · retour ${r.numeroVolRetour} le ${r.dateVolRetour}`}
            <span className="etat">{r.statut}</span></h3>
          <p>Compte {r.compte} · hôtel du {r.dateArrivee} au {r.dateDepart}<br />
            Vols {r.prixVol} · hôtel {r.prixHotel} · remboursé {r.montantRembourse}
            {r.motifEchec && <><br />Motif : {r.motifEchec}</>}</p>
          {['VOL', 'HOTEL', 'TOUT'].map((e) => <button key={e} onClick={() => annuler(r.id, e)}>Annuler {e}</button>)}
        </article>
      ))}
      {!liste.erreur && liste.barre}
    </>
  )
}

function Partenaires({ api }) {
  const { vols, chambres } = useVolsEtChambres(api)
  const [vol, setVol] = useState('')
  const [chambre, setChambre] = useState('')
  const [resultat, setResultat] = useState(null)

  async function agir(url) {
    const r = await api('POST', url)
    setResultat(r)
  }
  const volChoisi = vols.find((v) => cleDe(v) === vol) ?? vols[0]

  return (
    <>
      <h2>Annulation par la compagnie</h2>
      <p>Réservé à « compagnie » ou « admin ». Les clients concernés sont remboursés intégralement.</p>
      <select value={vol} onChange={(e) => setVol(e.target.value)}>
        {vols.map((v) => <option key={cleDe(v)} value={cleDe(v)}>{v.numero} le {v.dateDepart}</option>)}
      </select>
      <button disabled={!volChoisi}
        onClick={() => agir(`/o/api/v1/vols/${volChoisi.numero}/${volChoisi.dateDepart}/annulation`)}>
        Annuler ce vol
      </button>
      <h2>Retrait d'une chambre</h2>
      <p>Réservé à « hotelier » ou « admin ».</p>
      <select value={chambre} onChange={(e) => setChambre(e.target.value)}>
        {chambres.map((c) => <option key={c.id} value={c.id}>{c.type}</option>)}
      </select>
      <button disabled={!chambres.length}
        onClick={() => agir(`/o/api/v1/chambres/${chambre || chambres[0].id}/retrait`)}>
        Retirer cette chambre
      </button>
      {resultat?.ok
        ? <p className="message ok">{resultat.donnees.reservationsConcernees} réservation(s) concernée(s)</p>
        : <Message r={resultat} />}
    </>
  )
}

function Administration({ api }) {
  const { vols } = useVolsEtChambres(api)
  const comptes = usePage(api, '/p/api/v1/comptes')
  const [vol, setVol] = useState('')
  const [lu, setLu] = useState(null)
  const [prix, setPrix] = useState('')
  const [resultat, setResultat] = useState(null)
  const choisi = vols.find((v) => cleDe(v) === vol) ?? vols[0]

  async function lire() {
    const r = await api('GET', `/v/api/v1/vols/${choisi.numero}/${choisi.dateDepart}`)
    if (r.ok) {
      setLu({ ...r.donnees, etag: r.etag })
      setPrix(r.donnees.prix)
    }
    setResultat(r)
  }

  async function modifier() {
    const corps = { origine: lu.origine, destination: lu.destination, nombreSieges: lu.nombreSieges, prix: Number(prix) }
    setResultat(await api('PUT', `/v/api/v1/vols/${lu.numero}/${lu.dateDepart}`,
      { corps, entetes: { 'If-Match': lu.etag } }))
  }

  return (
    <>
      <h2>Modifier un prix (ETag / If-Match)</h2>
      <p>1. Lire le vol. 2. Modifier. 3. Modifier à nouveau sans relire : l'ETag est périmé, réponse 412.</p>
      <select value={vol} onChange={(e) => { setVol(e.target.value); setLu(null) }}>
        {vols.map((v) => <option key={cleDe(v)} value={cleDe(v)}>{v.numero} le {v.dateDepart}</option>)}
      </select>
      <button disabled={!choisi} onClick={lire}>Lire</button>
      {lu && (
        <p>ETag lu : <code>{lu.etag}</code><br />
          <input type="number" min="0" value={prix} onChange={(e) => setPrix(e.target.value)} />
          <button onClick={modifier}>Modifier le prix</button></p>
      )}
      <Message r={resultat} />
      <h2>Comptes <button onClick={comptes.charger}>Actualiser</button></h2>
      <p>La liste est réservée à « admin » (un client reçoit 403).</p>
      {comptes.erreur ? <Message r={comptes.erreur} /> : (
        <>
          <table>
            <thead><tr><th>Compte</th><th>Solde</th></tr></thead>
            <tbody>{comptes.lignes.map((c) => <tr key={c.numero}><td>{c.numero}</td><td>{c.solde}</td></tr>)}</tbody>
          </table>
          {comptes.barre}
        </>
      )}
    </>
  )
}
