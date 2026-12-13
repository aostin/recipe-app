import { Link } from 'react-router-dom';
import type { RecipeCardData } from '../../shared/api/recipes';
import { Badge } from '../../shared/components/Panel';
import { Icon } from '../../shared/components/Icon';

const dateFormatter = new Intl.DateTimeFormat('es-ES', { day: 'numeric', month: 'short', year: 'numeric' });

/** One interactive surface: the entire card opens its canonical recipe route. */
export function RecipeCard({ recipe }: { recipe: RecipeCardData }) {
  const title = recipe.title.trim() || 'Borrador sin título';
  const date = new Date(recipe.updatedAt);
  return (
    <Link className="recipe-card" to={`/recipes/${encodeURIComponent(recipe.recipeId)}`}>
      <div className="badges recipe-card__badges">
        <Badge>{recipe.lifecycle === 'SAVED' ? 'Guardada' : 'Borrador'}</Badge><Badge muted><Icon name="lock" /> Privada</Badge>
      </div>
      <h3 className="recipe-card__title">{title}</h3>
      <p className="recipe-card__origin">
        {recipe.sourceType === 'ORIGINAL' ? 'Receta propia' : 'Fuente externa'}
        {recipe.sourceType === 'EXTERNAL' && recipe.sourceName?.trim() ? ` · ${recipe.sourceName}` : ''}
      </p>
      <div className="recipe-card__footer">
        <span>Actualizado <time dateTime={recipe.updatedAt}>{Number.isNaN(date.getTime()) ? 'sin fecha' : dateFormatter.format(date)}</time></span>
        <span className="recipe-card__open" aria-hidden="true">Abrir <Icon name="arrow" /></span>
      </div>
    </Link>
  );
}
