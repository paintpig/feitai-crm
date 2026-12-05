export function buildTree(items, parentId = 0) {
  const list = items.map((item) => ({ ...item, children: [] }))
  const byId = new Map(list.map((item) => [item.id, item]))
  const roots = []

  for (const item of list) {
    const parent = byId.get(item.parentId)
    if (parent && item.parentId !== parentId) {
      parent.children.push(item)
    } else {
      roots.push(item)
    }
  }

  const prune = (nodes) => {
    nodes.forEach((node) => {
      prune(node.children)
      if (!node.children.length) delete node.children
    })
  }
  prune(roots)
  return roots
}
