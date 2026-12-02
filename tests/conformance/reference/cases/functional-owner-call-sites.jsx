import {captureOwnerStack, useLayoutEffect, useMemo, useState} from 'react';

function DiagnosticOwner({id}) {
  const [captured, setCaptured] = useState('pending');
  useLayoutEffect(() => {
    setCaptured(typeof captureOwnerStack === 'function' ? captureOwnerStack() : null);
  }, []);
  return <output data-testid={id} title={captured === 'pending' || captured === null ? '' : captured}>
    {captured === 'pending' ? 'pending' : captured === null ? 'absent' : 'present'}
  </output>;
}

function CallSiteForwarder({content}) { return content; }

export function FunctionalOwnerCallSites() {
  const retained = useMemo(() =>
    <DiagnosticOwner id="site-retained" />,
    []);
  return (
    <main>
      <DiagnosticOwner id="site-first" />
      <DiagnosticOwner id="site-second" />
      <DiagnosticOwner id="site-inline-a" /><DiagnosticOwner id="site-inline-b" />
      <CallSiteForwarder content={retained} />
    </main>
  );
}
