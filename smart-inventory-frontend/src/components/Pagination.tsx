interface Props {
  page: number;
  totalPages: number;
  totalElements: number;
  onPageChange: (page: number) => void;
}
export function Pagination({ page, totalPages, totalElements, onPageChange }: Props) {
  if (totalElements === 0) return null;
  return (
    <div className="pagination">
      <span>Showing page {page + 1} of {Math.max(totalPages, 1)} ({totalElements} total)</span>
      <div className="actions">
        <button className="btn btn-sm" disabled={page <= 0} onClick={() => onPageChange(page - 1)}>Previous</button>
        <button className="btn btn-sm" disabled={page + 1 >= totalPages} onClick={() => onPageChange(page + 1)}>Next</button>
      </div>
    </div>
  );
}
