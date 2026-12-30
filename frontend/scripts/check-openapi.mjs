import assert from 'node:assert/strict'
import { readFileSync, readdirSync } from 'node:fs'
import { z } from 'zod'

const read = (url) => readFileSync(url, 'utf8')
const docs = new URL('../../docs/', import.meta.url)
const api = JSON.parse(read(new URL('Planova.openapi.json', docs)))
const google = JSON.parse(read(new URL('GoogleAuth.openapi.json', docs)))
const auth = new URL('../../backend/src/main/java/com/planova/backend/auth/', import.meta.url)
const schemas = api.components.schemas
assert.equal(api.openapi, '3.1.0')
assert.equal(google.openapi, api.openapi)

for (const [name, schema] of Object.entries(schemas)) {
  assert.deepEqual(schema.required.sort(), Object.keys(schema.properties).sort(), name)
  const validator = z.fromJSONSchema(schema)
  validator.parse(schema.example)
  for (const key of schema.required) {
    const incomplete = { ...schema.example }
    delete incomplete[key]
    assert(!validator.safeParse(incomplete).success, name + '.' + key)
  }
}

const routes = new Set()
const expected = {
  'post /register': ['Registration', 'Registered', 201, 400, 409, 422],
  'post /login': ['Login', 'Session', 200, 400, 401, 403, 429],
  'post /refresh': [null, 'Session', 200, 401, 403],
  'post /logout': [null, null, 204, 403],
  'get /me': [null, 'Profile', 200, 401],
  'patch /me': ['UpdateProfile', 'Profile', 200, 400, 401, 409, 422],
  'post /change-password': ['ChangePassword', null, 204, 400, 401, 422],
}
for (const [key, [request, response, success, ...errors]] of Object.entries(expected)) {
  const [method, path] = key.split(' ')
  const op = api.paths['/api/v1/auth' + path][method]
  const ref = (name) => '#/components/schemas/' + name
  if (request) {
    assert.equal(op.requestBody.required, true, key)
    assert.equal(op.requestBody.content['application/json'].schema.$ref, ref(request), key)
  } else assert.equal(op.requestBody, undefined, key)
  const ok = op.responses[success]
  if (response) assert.equal(ok.content['application/json'].schema.$ref, ref(response), key)
  else assert.equal(ok.content, undefined, key)
  for (const status of errors) {
    assert.equal(
      op.responses[status].content['application/problem+json'].schema.$ref,
      ref('Problem'),
      key,
    )
  }
  if (path === '/me' || path === '/change-password') assert.deepEqual(op.security, [{ bearer: [] }])
  if (['/refresh', '/login', '/logout'].includes(path)) {
    assert(op.parameters.some((p) => p.in === 'header' && p.name === 'Origin' && p.required))
  }
}
assert.deepEqual(api.paths['/api/v1/auth/refresh'].post.security, [{ refreshCookie: [] }])
assert(api.paths['/api/v1/auth/login'].post.responses[429].headers['Retry-After'])
for (const [path, item] of Object.entries(api.paths)) {
  const route = item.$ref ? google.paths[path] : item
  if (item.$ref) {
    assert.equal(item.$ref, './GoogleAuth.openapi.json#/paths/' + path.replaceAll('/', '~1'))
    assert(route, path)
  }
  for (const [method, operation] of Object.entries(route)) {
    routes.add(method + ' ' + path)
    assert(operation.summary && Object.keys(operation.responses).length, path)
    for (const security of operation.security ?? []) {
      for (const key of Object.keys(security))
        assert(Object.hasOwn(api.components.securitySchemes, key))
    }
    for (const body of [operation.requestBody, ...Object.values(operation.responses)]) {
      if (!body) continue
      assert(body.description || body === operation.requestBody, path)
      for (const media of Object.values(body.content ?? {})) {
        const ref = media.schema.$ref
        if (ref) {
          assert.match(ref, /^#\/components\/schemas\/\w+$/)
          assert(Object.hasOwn(schemas, ref.split('/').at(-1)), ref)
        } else {
          z.fromJSONSchema(media.schema).parse(media.example)
        }
      }
    }
  }
}

// Match the literal mappings used by the current Spring MVC controllers.
function controllerRoutes(module) {
  const mapped = new Set()
  for (const file of readdirSync(new URL('controller/', module)).filter((f) =>
    f.endsWith('Controller.java'),
  )) {
    const source = read(new URL('controller/' + file, module))
    const prefix = source.match(/@RequestMapping\("([^"]+)"\)/)?.[1] ?? ''
    const matches = [
      ...source.matchAll(/@(Get|Post|Patch|Put|Delete)Mapping\((?:path\s*=\s*)?"([^"]*)"/g),
    ]
    assert.equal(
      matches.length,
      source.match(/@(Get|Post|Patch|Put|Delete)Mapping\b/g)?.length,
      file,
    )
    for (const [, method, path] of matches) mapped.add(method.toLowerCase() + ' ' + prefix + path)
  }
  return mapped
}
const mapped = controllerRoutes(auth)
mapped.add('get /oauth2/authorization/google')
mapped.add('get /login/oauth2/code/google')
assert.deepEqual(routes, mapped)

const work = JSON.parse(read(new URL('Workspace.openapi.json', docs)))
// Verify the workspace invitation contract.
const invitations = JSON.parse(read(new URL('WorkspaceInvitations.openapi.json', docs)))
const inviteSchemas = invitations.components.schemas
const inviteRoot = '/api/v1/workspaces/{w}/invites'
const operations = [
  ['post', inviteRoot, 'CreateInvitation', '201', 'PendingInvitation'],
  ['get', inviteRoot, null, '200', 'PendingPage'],
  ['post', inviteRoot + '/{id}/resend', 'InvitationVersion', '200', 'PendingInvitation'],
  ['delete', inviteRoot + '/{id}', null, '204', null],
  ['post', '/api/v1/invites/preview', 'LinkInput', '200', 'Preview'],
  ['post', '/api/v1/invites/accept', 'LinkInput', '200', 'Accepted'],
]
assert.equal(Object.values(invitations.paths).flatMap(Object.keys).length, operations.length)
for (const [method, path, input, status, output] of operations) {
  const op = invitations.paths[path][method]
  assert.deepEqual(op.security, path.endsWith('/preview') ? [] : [{ bearer: [] }])
  assert(!op.parameters.some((p) => /token/i.test(p.name)))
  if (input) {
    assert(op.requestBody.required)
    assert.equal(
      op.requestBody.content['application/json'].schema.$ref,
      '#/components/schemas/' + input,
    )
  } else assert(!op.requestBody)
  assert(op.responses[status])
  for (const [code, response] of Object.entries(op.responses)) {
    if (code === '204') assert(!response.content)
    else if (code === status)
      assert.equal(
        response.content['application/json'].schema.$ref,
        '#/components/schemas/' + output,
      )
    else
      assert.equal(
        response.content['application/problem+json'].schema.$ref,
        './Planova.openapi.json#/components/schemas/Problem',
      )
  }
}
assert.deepEqual(Object.keys(inviteSchemas.Preview.properties).sort(), [
  'expiresAt',
  'role',
  'workspaceName',
])
for (const [name, definition] of Object.entries(inviteSchemas)) {
  const schema = structuredClone(definition)
  if (name === 'LinkInput') {
    assert(schema.properties.token.writeOnly && !schema.example)
    continue
  }
  assert(!Object.keys(schema.properties).some((key) => /token|hash|secret/i.test(key)))
  if (schema.properties.items) {
    const list = schema.properties.items
    list.items = schemaFor(list.items.$ref, inviteSchemas)
    assert.deepEqual(list.items, inviteSchemas.PendingInvitation)
  }
  z.fromJSONSchema(schema).parse(schema.example)
}
console.log('Checked six invitation operations (no runtime verification).')
const workspaceRoutes = new Set()
const definitions = work.components.schemas
assert.deepEqual(work.security, [{ bearer: [] }])
assert.equal(work.components.securitySchemes.bearer.scheme, 'bearer')
function schemaFor(ref, source = definitions) {
  assert.match(ref, /^#\/components\/schemas\/\w+$/)
  const schema = source[ref.split('/').at(-1)]
  assert(schema, ref)
  return schema
}
for (const [name, definition] of Object.entries(definitions)) {
  const schema = structuredClone(definition)
  const list = schema.properties.items
  if (list) list.items = schemaFor(list.items.$ref)
  assert.deepEqual(schema.required.sort(), Object.keys(schema.properties).sort(), name)
  z.fromJSONSchema(schema).parse(schema.example)
}
for (const [path, item] of Object.entries(work.paths)) {
  for (const [method, op] of Object.entries(item)) {
    workspaceRoutes.add(method + ' ' + path)
    assert(!op.security)
    assert(op.responses['401'])
    if (method === 'delete') assert(op.parameters.some((p) => p.name === 'version' && p.required))
    if (['patch', 'post'].includes(method)) {
      const request = schemaFor(op.requestBody.content['application/json'].schema.$ref)
      if (path !== '/api/v1/workspaces') assert(request.required.includes('version'))
    }
    for (const [status, res] of Object.entries(op.responses)) {
      if (Number(status) >= 400)
        assert.equal(
          res.content['application/problem+json'].schema.$ref,
          './Planova.openapi.json#/components/schemas/Problem',
        )
      else if (status !== '204') schemaFor(res.content['application/json'].schema.$ref)
    }
  }
}
assert.deepEqual(workspaceRoutes, controllerRoutes(new URL('../workspace/', auth)))
console.log(
  'Checked ' +
    workspaceRoutes.size +
    ' workspace operations and ' +
    Object.keys(definitions).length +
    ' schema examples.',
)

for (const [dto, name] of Object.entries({
  ChangePasswordRequest: 'ChangePassword',
  LoginRequest: 'Login',
  RegistrationRequest: 'Registration',
  UpdateProfileRequest: 'UpdateProfile',
  AuthenticationResponse: 'Session',
  UserProfileResponse: 'Profile',
})) {
  const dir = dto.endsWith('Request') ? 'request' : 'response'
  const source = read(new URL('dto/' + dir + '/' + dto + '.java', auth))
  const getters = [...source.matchAll(/public [\w<>]+ get(\w+)\(\)/g)]
  const fields = getters.map(([, field]) => field[0].toLowerCase() + field.slice(1))
  assert.deepEqual(fields.sort(), schemas[name].required, dto)
}
console.log(
  'Checked ' + routes.size + ' operations and ' + Object.keys(schemas).length + ' schema examples.',
)

const projects = JSON.parse(read(new URL('Projects.openapi.json', docs)))
const projectRoutes = controllerRoutes(new URL('../project/', auth))
for (const route of controllerRoutes(new URL('../invitation/', auth))) {
  if (!route.includes('/workspaces/')) projectRoutes.add(route)
}
const documented = new Set()
assert.deepEqual(projects.security, [{ bearer: [] }])
for (const [path, methods] of Object.entries(projects.paths)) {
  for (const [method, operation] of Object.entries(methods)) {
    documented.add(method + ' ' + path)
    if (path === '/api/v1/invites/preview') assert.deepEqual(operation.security, [])
    else assert.equal(operation.security, undefined)
    if (method === 'delete')
      assert(operation.parameters.some((p) => p.name === 'version' && p.required))
    if (operation.requestBody) {
      const body = schemaFor(
        operation.requestBody.content['application/json'].schema.$ref,
        projects.components.schemas,
      )
      if (method === 'patch' || /\/(archive|restore|resend)$/.test(path))
        assert(body.required.includes('version'))
    }
    for (const response of Object.values(operation.responses)) {
      for (const media of Object.values(response.content ?? {}))
        schemaFor(media.schema.$ref, projects.components.schemas)
    }
  }
}
assert.deepEqual(documented, projectRoutes)
assert.deepEqual(projects.components.schemas.CreateInvite.properties.role.enum, [
  'MANAGER',
  'MEMBER',
])
assert(projects.components.schemas.Link.properties.token.writeOnly)
console.log('Checked ' + documented.size + ' project operations including shared invitation links.')
