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
const mapped = new Set()
for (const file of readdirSync(new URL('controller/', auth)).filter((f) =>
  f.endsWith('Controller.java'),
)) {
  const source = read(new URL('controller/' + file, auth))
  const prefix = source.match(/@RequestMapping\("([^"]+)"\)/)?.[1] ?? ''
  const matches = [
    ...source.matchAll(/@(Get|Post|Patch|Put|Delete)Mapping\((?:path\s*=\s*)?"([^"]+)"/g),
  ]
  assert.equal(matches.length, source.match(/@(Get|Post|Patch|Put|Delete)Mapping\b/g)?.length, file)
  for (const [, method, path] of matches) mapped.add(method.toLowerCase() + ' ' + prefix + path)
}
mapped.add('get /oauth2/authorization/google')
mapped.add('get /login/oauth2/code/google')
assert.deepEqual(routes, mapped)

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
