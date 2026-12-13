import { useEffect } from 'react';
import { Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { RecipeEditPage } from '../features/recipes/RecipeEditPage';
import { RecipeListPage } from '../features/recipes/RecipeListPage';
import { NewRecipePage } from '../features/recipes/NewRecipePage';
import { RecipeDetailPage } from '../features/recipes/RecipeDetailPage';
import { Feedback } from '../shared/components/Feedback';
import { Icon } from '../shared/components/Icon';
import { DevelopmentSession, useDevelopmentSession, type DevActor } from './DevelopmentSession';

function Workspace() {
  const { session, selectActor } = useDevelopmentSession();
  const location = useLocation();
  useEffect(() => { document.getElementById('page-heading')?.focus(); }, [location.pathname]);
  return <>
    <a className="skip-link" href="#main">Saltar al contenido</a>
    <header className="site-header"><div className="site-header__inner"><Link className="brand" to="/recipes" aria-label="Cuaderno, inicio"><span className="brand__symbol"><Icon name="leaf" /></span><span>cuaderno<span className="brand__subtitle">RECIPE APP</span></span></Link><nav aria-label="Navegación principal"><NavLink className="nav-link" to="/recipes" end><Icon name="book" /> Mis recetas</NavLink><NavLink className="nav-link" to="/recipes/new"><Icon name="plus" /> Nuevo borrador</NavLink></nav></div></header>
    <div className="development-bar"><div className="development-bar__inner"><div><span className="status-dot" /><strong>Entorno local</strong><span className="development-caption">Identidad y parser simulados</span></div>{import.meta.env.DEV && <div className="actor-picker"><label htmlFor="development-actor">Usuario de prueba</label><select id="development-actor" value={session.actor ?? ''} onChange={event => selectActor(event.target.value ? event.target.value as DevActor : null)}><option value="">Selecciona un usuario</option><option value="dev-user-a">Usuario A · dev-user-a</option><option value="dev-user-b">Usuario B · dev-user-b</option></select></div>}</div></div>
    <main id="main" className="main-container" tabIndex={-1}>
      {!import.meta.env.DEV ? <Feedback title="Esta entrega funciona en desarrollo local">Arranca el frontend con npm run dev y la API en modo Quarkus dev. El build estático todavía no tiene autenticación de producción.</Feedback> : <>
        {!session.actor && <Feedback title="Elige un usuario para empezar">Usa el selector de la cabecera. Los borradores de cada usuario son privados.</Feedback>}
        <div key={session.revision}><Routes>
          <Route path="/" element={<Navigate to="/recipes" replace />} />
          <Route path="/recipes" element={<RecipeListPage />} />
          <Route path="/recipes/new" element={<NewRecipePage />} />
          <Route path="/recipes/:recipeId/edit" element={<RecipeEditPage />} />
          <Route path="/recipes/:recipeId" element={<RecipeDetailPage />} />
          <Route path="*" element={<div className="not-found"><h1 id="page-heading" tabIndex={-1}>Esta página no está en el cuaderno.</h1><Link className="text-link" to="/recipes/new">Crear un borrador</Link></div>} />
        </Routes></div>
      </>}
    </main>
    <footer className="site-footer"><span>Hecho para conservar lo que te gusta cocinar.</span><span>Tu cuaderno, receta a receta.<Icon name="leaf" /></span></footer>
  </>;
}
export function App() { return <DevelopmentSession><Workspace /></DevelopmentSession>; }
