import { Button } from '@/components/ui/button'
export function Pager({
  data,
  onPage,
}: {
  data: { page: number; size: number; total: number }
  onPage: (page: number) => void
}) {
  const { page, size, total } = data
  if (!page && total <= size) return null
  return (
    <div className="flex items-center justify-between gap-2 text-sm">
      <Button variant="outline" disabled={!page} onClick={() => onPage(page - 1)}>
        Previous
      </Button>
      <span>Page {page + 1}</span>
      <Button
        variant="outline"
        disabled={(page + 1) * size >= total}
        onClick={() => onPage(page + 1)}
      >
        Next
      </Button>
    </div>
  )
}
