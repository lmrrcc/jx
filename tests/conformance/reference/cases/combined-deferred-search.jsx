import {Component, createContext, useContext, useDeferredValue, useEffect, useId,
  useLayoutEffect, useMemo, useRef, useState, use, Suspense} from 'react';
import {log} from '../bench.js';

const Policy = createContext('light');
const ready = {query: 'ready', value: null};
class Requests {
  requests = new Map();
  request(query) {
    if (query === 'ready') return ready;
    if (this.requests.has(query)) return this.requests.get(query).request;
    if (this.requests.size >= 8) throw new Error('Search fixture request limit reached');
    let resolve, reject;
    const value = new Promise((yes, no) => { resolve = yes; reject = no; });
    const request = {query, value};
    this.requests.set(query, {request, resolve, reject});
    return request;
  }
  complete(query, fail, audit) {
    const pending = this.requests.get(query);
    if (!pending) throw new Error('Search was not started: ' + query);
    pending.request.value.then(() => audit('resolved ' + query), () => audit('rejected ' + query));
    if (fail) pending.reject(new Error('search failed ' + query));
    else pending.resolve(query);
  }
  close() { for (const pending of this.requests.values()) pending.resolve(pending.request.query); }
}
class Boundary extends Component {
  state = {error: null};
  static getDerivedStateFromError(error) { return {error}; }
  render() {
    return this.state.error ? <p role="alert">failed: {this.state.error.message}</p> : this.props.children;
  }
}
function Results({selection}) {
  const [count, setCount] = useState(0);
  const notes = useRef(null);
  const id = useId();
  const data = selection.request.value === null ? selection.request.query : use(selection.request.value);
  const result = selection.policy + ':' + data;
  useLayoutEffect(() => {
    log('search layout ' + result + ' ' + notes.current.value);
    return () => log('search unlayout ' + result);
  }, [result]);
  useEffect(() => {
    log('search effect ' + result);
    return () => log('search cleanup ' + result);
  }, [result]);
  return <article data-testid="search-results">
    <p data-testid="search-value">{result}</p><p data-testid="search-count">{count}</p>
    <button onClick={() => setCount(value => value + 1)}>Increment result</button>
    <label htmlFor={id}>Result notes</label><input id={id} ref={notes} defaultValue="draft" />
  </article>;
}
function Owner({request}) {
  const policy = useContext(Policy);
  const selected = useMemo(() => ({request, policy}), [request, policy]);
  const deferred = useDeferredValue(selected);
  return <section data-testid="search-owner">
    <p data-testid="search-freshness">{selected === deferred ? 'ready' : 'stale'}</p>
    <Boundary><Suspense fallback={<p data-testid="search-fallback">Searching</p>}>
      <Results selection={deferred} />
    </Suspense></Boundary>
  </section>;
}
export function CombinedDeferredSearch() {
  const requests = useMemo(() => new Requests(), []);
  const [request, setRequest] = useState(ready);
  const [policy, setPolicy] = useState('light');
  const [audit, setAudit] = useState('none');
  const [epoch, setEpoch] = useState(0);
  const [shown, setShown] = useState(true);
  const id = useId();
  useEffect(() => () => requests.close(), [requests]);
  return <main>
    <label htmlFor={id}>Search query</label>
    <input id={id} value={request.query} onChange={event => setRequest(requests.request(event.target.value))} />
    <button onClick={() => setPolicy('dark')}>Dark search policy</button>
    <button onClick={() => requests.complete('slow', false, setAudit)}>Resolve slow</button>
    <button onClick={() => requests.complete('fast', false, setAudit)}>Resolve fast</button>
    <button onClick={() => requests.complete('broken', true, setAudit)}>Reject broken</button>
    <button onClick={() => requests.complete('abandoned', false, setAudit)}>Resolve abandoned</button>
    <button onClick={() => setShown(false)}>Hide results</button>
    <button onClick={() => { setRequest(ready); setEpoch(value => value + 1); setShown(true); }}>Reset results</button>
    <p data-testid="search-completion">{audit}</p><p data-testid="search-sibling">search controls survive</p>
    <Policy value={policy}>{shown ? <Owner key={epoch} request={request} /> : null}</Policy>
  </main>;
}
