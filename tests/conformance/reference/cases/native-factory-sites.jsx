import {captureOwnerStack, createElement, useLayoutEffect, useMemo, useState} from 'react';

function DiagnosticOwner({id}) {
  const [captured, setCaptured] = useState('pending');
  useLayoutEffect(() => { setCaptured(captureOwnerStack()); }, []);
  return <output data-testid={id} title={captured === 'pending' || captured === null ? '' : captured}>
    {captured === 'pending' ? 'pending' : captured === null ? 'absent' : 'present'}
  </output>;
}
function firstSite(child, id) { return createElement(child, {id}); } // factory-first
function secondSite(child, id) { return createElement(child, {id}); } // factory-second
function retainedSite(child, id) { return createElement(child, {id}); } // factory-retained
function FactoryForwarder({content}) { return content; }
function NativeFactoryOwner() {
  const saved = useMemo(() => retainedSite(DiagnosticOwner, 'factory-retained'), []);
  return createElement('main', null,
    firstSite(DiagnosticOwner, 'factory-first'), secondSite(DiagnosticOwner, 'factory-second'),
    createElement(FactoryForwarder, {content: saved}));
}
export function NativeFactorySites() {
  return <section data-testid="factory-probe"><NativeFactoryOwner /></section>;
}
